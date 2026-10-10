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
import java.util.Optional;

/** Mensalidade dos profissionais: situação, início do pagamento e eventos vindos do Stripe. */
@Slf4j
@Service
@RequiredArgsConstructor
public class AssinaturaService {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    private final StripeGateway stripe;
    private final UserRepository userRepository;
    private final PrestadorRepository prestadorRepository;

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
        return stripe.criarCheckout(usuario.getId(), usuario.getEmail(), prestador.getStripeCustomerId());
    }

    /** Devolve o endereço do portal do Stripe (cartão, faturas e cancelamento). */
    @Transactional(readOnly = true)
    public String abrirPortal(String email) {
        exigirCobrancaLigada();
        PrestadorModel prestador = prestadorDe(email);
        if (prestador.getStripeCustomerId() == null) throw new BadRequestException("Você ainda não tem uma assinatura para gerenciar.");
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
        if (!interessa || evento.assinaturaId() == null) return;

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
        prestador.setStripeSubscriptionId(assinatura.id());
        prestador.setStripeCustomerId(assinatura.clienteId());
        prestador.setAssinaturaStatus(AssinaturaStatus.doStripe(assinatura.status()));
        Long fim = prestador.getAssinaturaStatus() == AssinaturaStatus.EM_TESTE && assinatura.fimDoTeste() != null
                ? assinatura.fimDoTeste() : assinatura.fimDoPeriodo();
        prestador.setAssinaturaValidaAte(fim == null ? null : LocalDateTime.ofInstant(Instant.ofEpochSecond(fim), FUSO));
        prestador.setCancelaNoFimDoPeriodo(assinatura.cancelaNoFim());
        log.info("Assinatura do profissional {} agora está {}", prestador.getId(), prestador.getAssinaturaStatus());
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
