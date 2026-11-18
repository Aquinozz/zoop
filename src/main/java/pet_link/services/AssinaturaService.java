package pet_link.services;

import com.stripe.exception.SignatureVerificationException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pet_link.dtos.AssinaturaDTO;
import pet_link.enums.AssinaturaStatus;
import pet_link.exceptions.BadRequestException;
import pet_link.exceptions.ResourceNotFoundException;
import pet_link.models.PrestadorModel;
import pet_link.models.Users;
import pet_link.repositories.PrestadorRepository;
import pet_link.repositories.UserRepository;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Optional;

/** Mensalidade dos profissionais: situação, início do pagamento e eventos vindos do Stripe. */
@Slf4j
@Service
@RequiredArgsConstructor
public class AssinaturaService {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private final StripeGateway stripe;
    private final UserRepository userRepository;
    private final PrestadorRepository prestadorRepository;
    private final NotificacaoService notificacaoService;

    @Transactional(readOnly = true)
    public AssinaturaDTO situacao(String email) {
        return paraDTO(prestadorDe(email));
    }

    /** Devolve o endereço da página de pagamento do Stripe. */
    @Transactional(readOnly = true)
    public String iniciarCheckout(String email) {
        exigirCobrancaLigada();
        Users usuario = usuario(email);
        PrestadorModel prestador = prestadorDe(usuario);
        AssinaturaStatus status = prestador.getAssinaturaStatus();
        if (status == AssinaturaStatus.EM_TESTE || status == AssinaturaStatus.ATIVA) {
            throw new BadRequestException("Sua assinatura já está em dia. Use \"Gerenciar pagamento\" para alterar o cartão ou cancelar.");
        }
        // Com pagamento atrasado a assinatura ainda existe: assinar de novo criaria uma segunda cobrança.
        if (status == AssinaturaStatus.ATRASADA && prestador.getStripeCustomerId() != null) {
            throw new BadRequestException("Há um pagamento pendente na sua assinatura. Use \"Atualizar pagamento\" para regularizar.");
        }
        log.info("Checkout da mensalidade iniciado pelo profissional {}", usuario.getId());
        return stripe.criarCheckout(usuario.getId(), usuario.getEmail(), prestador.getStripeCustomerId());
    }

    /** Devolve o endereço do portal do Stripe (cartão, faturas e cancelamento). */
    @Transactional(readOnly = true)
    public String abrirPortal(String email) {
        exigirCobrancaLigada();
        PrestadorModel prestador = prestadorDe(email);
        if (prestador.getStripeCustomerId() == null) throw new BadRequestException("Você ainda não tem uma assinatura para gerenciar.");
        log.info("Portal de pagamento aberto pelo profissional {}", prestador.getId());
        return stripe.criarPortal(prestador.getStripeCustomerId());
    }

    /**
     * Trata um webhook do Stripe. Em vez de confiar nos dados do evento, busca a assinatura no Stripe e grava o
     * estado atual dela: assim um evento repetido ou fora de ordem não deixa a situação errada.
     *
     * @throws SignatureVerificationException se o evento não foi assinado pelo Stripe
     */
    @Transactional
    public void processarEvento(String corpo, String cabecalhoDeAssinatura) throws SignatureVerificationException {
        StripeGateway.Evento evento = stripe.validarEvento(corpo, cabecalhoDeAssinatura);
        boolean interessa = evento.tipo().equals("checkout.session.completed") || evento.tipo().startsWith("customer.subscription.");
        if (!interessa || evento.assinaturaId() == null) {
            log.debug("Stripe: evento {} ignorado", evento.tipo());
            return;
        }
        log.info("Stripe: processando o evento {} da assinatura {}", evento.tipo(), evento.assinaturaId());

        StripeGateway.Assinatura assinatura = stripe.buscarAssinatura(evento.assinaturaId());
        Optional<PrestadorModel> dono = prestadorRepository.findByStripeSubscriptionId(assinatura.id());
        if (dono.isEmpty() && assinatura.usuarioId() != null) {
            dono = userRepository.findById(assinatura.usuarioId()).map(Users::getPrestador);
        }
        if (dono.isEmpty()) {
            log.warn("Stripe: evento {} de uma assinatura sem profissional correspondente ({})", evento.tipo(), assinatura.id());
            return;
        }

        PrestadorModel prestador = dono.get();
        // Uma assinatura antiga já encerrada não pode derrubar a assinatura nova do mesmo profissional.
        if (prestador.getStripeSubscriptionId() != null && !prestador.getStripeSubscriptionId().equals(assinatura.id())
                && AssinaturaStatus.doStripe(assinatura.status()) == AssinaturaStatus.CANCELADA) {
            return;
        }
        AssinaturaStatus anterior = prestador.getAssinaturaStatus();
        prestador.setStripeSubscriptionId(assinatura.id());
        prestador.setStripeCustomerId(assinatura.clienteId());
        prestador.setAssinaturaStatus(AssinaturaStatus.doStripe(assinatura.status()));
        Long fim = prestador.getAssinaturaStatus() == AssinaturaStatus.EM_TESTE && assinatura.fimDoTeste() != null
                ? assinatura.fimDoTeste() : assinatura.fimDoPeriodo();
        prestador.setAssinaturaValidaAte(fim == null ? null : LocalDateTime.ofInstant(Instant.ofEpochSecond(fim), FUSO));
        prestador.setCancelaNoFimDoPeriodo(assinatura.cancelaNoFim());
        log.info("Assinatura do profissional {} agora está {}", prestador.getId(), prestador.getAssinaturaStatus());
        avisar(prestador, anterior, evento.tipo());
    }

    /** Avisa o profissional no site quando a situação muda ou quando o teste grátis está perto do fim. */
    private void avisar(PrestadorModel prestador, AssinaturaStatus anterior, String tipoDoEvento) {
        AssinaturaStatus atual = prestador.getAssinaturaStatus();
        String ate = prestador.getAssinaturaValidaAte() == null ? "" : prestador.getAssinaturaValidaAte().format(DATA);
        String texto = null;
        if (tipoDoEvento.equals("customer.subscription.trial_will_end") && atual == AssinaturaStatus.EM_TESTE) {
            texto = Boolean.TRUE.equals(prestador.getCancelaNoFimDoPeriodo())
                    ? "Seu período de teste termina em " + ate + " e a assinatura está cancelada: depois disso seu perfil sai da busca."
                    : "Seu período de teste termina em " + ate + ". A primeira cobrança da mensalidade acontece nessa data.";
        } else if (atual != anterior) {
            texto = switch (atual) {
                case EM_TESTE -> "Assinatura confirmada. Seu período de teste vai até " + ate + ".";
                case ATIVA -> anterior == AssinaturaStatus.EM_TESTE ? "Seu teste terminou e a mensalidade foi cobrada. Assinatura ativa."
                        : "Pagamento confirmado. Sua assinatura está ativa.";
                case ATRASADA -> "Não conseguimos cobrar sua mensalidade. Atualize a forma de pagamento para voltar a aparecer na busca.";
                case CANCELADA -> "Sua assinatura foi encerrada. Assine de novo para voltar a aparecer na busca e receber agendamentos.";
                default -> null;
            };
        }
        if (texto != null) notificacaoService.notificar(prestador.getUser(), texto, "/profissional/assinatura");
    }

    /** Situação inicial de quem se cadastra sozinho: sem cobrança configurada, entra como isento. */
    public AssinaturaStatus statusInicial() {
        return stripe.ativo() ? AssinaturaStatus.PENDENTE : AssinaturaStatus.ISENTO;
    }

    private AssinaturaDTO paraDTO(PrestadorModel prestador) {
        AssinaturaStatus status = prestador.getAssinaturaStatus() == null ? AssinaturaStatus.ISENTO : prestador.getAssinaturaStatus();
        return new AssinaturaDTO(status, AssinaturaStatus.emDia(status), prestador.getAssinaturaValidaAte(),
                Boolean.TRUE.equals(prestador.getCancelaNoFimDoPeriodo()), prestador.getStripeCustomerId() != null, stripe.ativo());
    }

    private void exigirCobrancaLigada() {
        if (!stripe.ativo()) throw new BadRequestException("A cobrança não está configurada neste ambiente.");
    }

    private Users usuario(String email) {
        return userRepository.findByEmail(email).orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));
    }

    private PrestadorModel prestadorDe(String email) {
        return prestadorDe(usuario(email));
    }

    private static PrestadorModel prestadorDe(Users usuario) {
        if (usuario.getPrestador() == null) throw new BadRequestException("Usuário não possui perfil de prestador.");
        return usuario.getPrestador();
    }
}
