package pet_link.services;

import com.stripe.exception.SignatureVerificationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pet_link.dtos.AssinaturaDTO;
import pet_link.enums.AssinaturaStatus;
import pet_link.exceptions.BadRequestException;
import pet_link.models.PrestadorModel;
import pet_link.models.Users;
import pet_link.repositories.PrestadorRepository;
import pet_link.repositories.UserRepository;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AssinaturaServiceTest {

    @Mock
    private StripeGateway stripe;
    @Mock
    private UserRepository userRepository;
    @Mock
    private PrestadorRepository prestadorRepository;

    @Mock
    private NotificacaoService notificacaoService;

    @InjectMocks
    private AssinaturaService service;

    private Users usuario;
    private PrestadorModel prestador;

    @BeforeEach
    void setUp() {
        prestador = new PrestadorModel();
        prestador.setId(5L);
        prestador.setAssinaturaStatus(AssinaturaStatus.PENDENTE);
        usuario = Users.builder().id(1L).nome("Vet").email("vet@test.com").prestador(prestador).build();
        lenient().when(userRepository.findByEmail(usuario.getEmail())).thenReturn(Optional.of(usuario));
        lenient().when(userRepository.findById(1L)).thenReturn(Optional.of(usuario));
        lenient().when(stripe.ativo()).thenReturn(true);
    }

    private void eventoDe(String tipo, StripeGateway.Assinatura assinatura) throws Exception {
        when(stripe.validarEvento("corpo", "sig")).thenReturn(new StripeGateway.Evento(tipo, assinatura.id()));
        when(stripe.buscarAssinatura(assinatura.id())).thenReturn(assinatura);
    }

    @Test
    void statusDoStripe_soTesteEAtivaFicamEmDia() {
        assertThat(AssinaturaStatus.doStripe("trialing")).isEqualTo(AssinaturaStatus.EM_TESTE);
        assertThat(AssinaturaStatus.doStripe("active")).isEqualTo(AssinaturaStatus.ATIVA);
        assertThat(AssinaturaStatus.doStripe("past_due")).isEqualTo(AssinaturaStatus.ATRASADA);
        assertThat(AssinaturaStatus.doStripe("incomplete")).isEqualTo(AssinaturaStatus.ATRASADA);
        assertThat(AssinaturaStatus.doStripe("algum_status_novo")).isEqualTo(AssinaturaStatus.ATRASADA);
        assertThat(AssinaturaStatus.doStripe("canceled")).isEqualTo(AssinaturaStatus.CANCELADA);

        assertThat(AssinaturaStatus.emDia(null)).isTrue();
        assertThat(AssinaturaStatus.emDia(AssinaturaStatus.ISENTO)).isTrue();
        assertThat(AssinaturaStatus.emDia(AssinaturaStatus.EM_TESTE)).isTrue();
        assertThat(AssinaturaStatus.emDia(AssinaturaStatus.ATIVA)).isTrue();
        assertThat(AssinaturaStatus.emDia(AssinaturaStatus.PENDENTE)).isFalse();
        assertThat(AssinaturaStatus.emDia(AssinaturaStatus.ATRASADA)).isFalse();
        assertThat(AssinaturaStatus.emDia(AssinaturaStatus.CANCELADA)).isFalse();
    }

    @Test
    void checkoutConcluido_liberaOProfissionalEmTesteEGuardaOsIds() throws Exception {
        when(prestadorRepository.findByStripeSubscriptionId("sub_1")).thenReturn(Optional.empty());
        eventoDe("checkout.session.completed", new StripeGateway.Assinatura("sub_1", "cus_1", "trialing", 1_800_000_000L, 1_802_000_000L, false, 1L));

        service.processarEvento("corpo", "sig");

        assertThat(prestador.getAssinaturaStatus()).isEqualTo(AssinaturaStatus.EM_TESTE);
        assertThat(prestador.getStripeSubscriptionId()).isEqualTo("sub_1");
        assertThat(prestador.getStripeCustomerId()).isEqualTo("cus_1");
        // Em teste, a validade é o fim do teste, não o do período.
        assertThat(prestador.getAssinaturaValidaAte().getYear()).isEqualTo(2027);
        assertThat(prestador.getAssinaturaValidaAte()).isEqualTo(java.time.LocalDateTime.ofInstant(java.time.Instant.ofEpochSecond(1_800_000_000L), java.time.ZoneId.of("America/Sao_Paulo")));
    }

    @Test
    void eventoRepetido_naoMudaOResultado() throws Exception {
        prestador.setStripeSubscriptionId("sub_1");
        when(prestadorRepository.findByStripeSubscriptionId("sub_1")).thenReturn(Optional.of(prestador));
        eventoDe("customer.subscription.updated", new StripeGateway.Assinatura("sub_1", "cus_1", "active", null, 1_802_000_000L, false, 1L));

        service.processarEvento("corpo", "sig");
        var depoisDoPrimeiro = prestador.getAssinaturaValidaAte();
        service.processarEvento("corpo", "sig");

        assertThat(prestador.getAssinaturaStatus()).isEqualTo(AssinaturaStatus.ATIVA);
        assertThat(prestador.getAssinaturaValidaAte()).isEqualTo(depoisDoPrimeiro);
        // Só a primeira vez mudou a situação, então só ela gera aviso.
        verify(notificacaoService, org.mockito.Mockito.times(1)).notificar(any(), anyString(), anyString());
    }

    @Test
    void pagamentoAtrasadoECancelamento_bloqueiam() throws Exception {
        prestador.setStripeSubscriptionId("sub_1");
        prestador.setAssinaturaStatus(AssinaturaStatus.ATIVA);
        when(prestadorRepository.findByStripeSubscriptionId("sub_1")).thenReturn(Optional.of(prestador));

        eventoDe("customer.subscription.updated", new StripeGateway.Assinatura("sub_1", "cus_1", "past_due", null, 1_802_000_000L, false, 1L));
        service.processarEvento("corpo", "sig");
        assertThat(AssinaturaStatus.emDia(prestador.getAssinaturaStatus())).isFalse();
        verify(notificacaoService).notificar(any(), org.mockito.ArgumentMatchers.contains("Não conseguimos cobrar"), org.mockito.ArgumentMatchers.eq("/profissional/assinatura"));

        eventoDe("customer.subscription.deleted", new StripeGateway.Assinatura("sub_1", "cus_1", "canceled", null, 1_802_000_000L, false, 1L));
        service.processarEvento("corpo", "sig");
        assertThat(prestador.getAssinaturaStatus()).isEqualTo(AssinaturaStatus.CANCELADA);
    }

    @Test
    void cancelamentoDeAssinaturaAntiga_naoDerrubaANova() throws Exception {
        prestador.setStripeSubscriptionId("sub_nova");
        prestador.setAssinaturaStatus(AssinaturaStatus.ATIVA);
        when(prestadorRepository.findByStripeSubscriptionId("sub_velha")).thenReturn(Optional.empty());
        eventoDe("customer.subscription.deleted", new StripeGateway.Assinatura("sub_velha", "cus_1", "canceled", null, 1_700_000_000L, false, 1L));

        service.processarEvento("corpo", "sig");

        assertThat(prestador.getAssinaturaStatus()).isEqualTo(AssinaturaStatus.ATIVA);
        assertThat(prestador.getStripeSubscriptionId()).isEqualTo("sub_nova");
    }

    @Test
    void eventoComAssinaturaInvalida_naoAlteraNada() throws Exception {
        when(stripe.validarEvento("corpo", "falso")).thenThrow(new SignatureVerificationException("assinatura inválida", "falso"));

        assertThatThrownBy(() -> service.processarEvento("corpo", "falso")).isInstanceOf(SignatureVerificationException.class);

        verify(stripe, never()).buscarAssinatura(anyString());
        assertThat(prestador.getAssinaturaStatus()).isEqualTo(AssinaturaStatus.PENDENTE);
    }

    @Test
    void eventosDeOutrosTipos_saoIgnorados() throws Exception {
        when(stripe.validarEvento("corpo", "sig")).thenReturn(new StripeGateway.Evento("invoice.created", "sub_1"));

        service.processarEvento("corpo", "sig");

        verify(stripe, never()).buscarAssinatura(anyString());
    }

    @Test
    void iniciarCheckout_recusaQuemJaEstaEmDia_eReaproveitaOCliente() {
        prestador.setStripeCustomerId("cus_1");
        when(stripe.criarCheckout(1L, "vet@test.com", "cus_1")).thenReturn("https://checkout.stripe.test/c/1");
        assertThat(service.iniciarCheckout(usuario.getEmail())).isEqualTo("https://checkout.stripe.test/c/1");

        prestador.setAssinaturaStatus(AssinaturaStatus.ATIVA);
        assertThatThrownBy(() -> service.iniciarCheckout(usuario.getEmail())).isInstanceOf(BadRequestException.class);
    }

    @Test
    void semStripeConfigurado_cadastroEntraIsentoENaoHaCheckout() {
        when(stripe.ativo()).thenReturn(false);

        assertThat(service.statusInicial()).isEqualTo(AssinaturaStatus.ISENTO);
        assertThatThrownBy(() -> service.iniciarCheckout(usuario.getEmail())).isInstanceOf(BadRequestException.class);
        verify(stripe, never()).criarCheckout(any(), anyString(), any());

        AssinaturaDTO situacao = service.situacao(usuario.getEmail());
        assertThat(situacao.cobrancaLigada()).isFalse();
    }

    @Test
    void comStripeConfigurado_cadastroProprioNasceAguardandoAssinatura() {
        assertThat(service.statusInicial()).isEqualTo(AssinaturaStatus.PENDENTE);
        assertThat(service.situacao(usuario.getEmail()).emDia()).isFalse();
    }

    @Test
    void testePertoDoFim_avisaMesmoSemMudarASituacao() throws Exception {
        prestador.setStripeSubscriptionId("sub_1");
        prestador.setAssinaturaStatus(AssinaturaStatus.EM_TESTE);
        when(prestadorRepository.findByStripeSubscriptionId("sub_1")).thenReturn(Optional.of(prestador));
        eventoDe("customer.subscription.trial_will_end", new StripeGateway.Assinatura("sub_1", "cus_1", "trialing", 1_800_000_000L, 1_802_000_000L, false, 1L));

        service.processarEvento("corpo", "sig");

        verify(notificacaoService).notificar(any(), org.mockito.ArgumentMatchers.contains("período de teste termina em"), org.mockito.ArgumentMatchers.eq("/profissional/assinatura"));
    }
}
