package pet_link.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import pet_link.enums.AssinaturaStatus;
import pet_link.enums.ConteudoStatus;
import pet_link.exceptions.BadRequestException;
import pet_link.exceptions.ForbiddenException;
import pet_link.models.PetModel;
import pet_link.models.PostModel;
import pet_link.models.PrestadorModel;
import pet_link.models.RolesEntity;
import pet_link.models.VacinaPet;
import pet_link.models.Users;
import pet_link.repositories.ComentarioRepository;
import pet_link.repositories.FavoritoRepository;
import pet_link.repositories.NotificacaoRepository;
import pet_link.repositories.PetRepository;
import pet_link.repositories.PostRepository;
import pet_link.repositories.SeguidorRepository;
import pet_link.repositories.UserRepository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private ArquivoService arquivoService;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private StripeGateway stripe;
    @Mock
    private AppointmentService appointmentService;
    @Mock
    private PostRepository postRepository;
    @Mock
    private ComentarioRepository comentarioRepository;
    @Mock
    private SeguidorRepository seguidorRepository;
    @Mock
    private NotificacaoRepository notificacaoRepository;
    @Mock
    private PetRepository petRepository;
    @Mock
    private FavoritoRepository favoritoRepository;
    @Mock
    private GrupoService grupoService;

    @Mock
    private GoogleService googleService;

    @InjectMocks
    private UsuarioService service;

    private Users usuario(String email, String role) {
        Users user = Users.builder().id(7L).nome("Bianca").email(email).senha("hash").fotoUrl("/uploads/usuarios/u7.jpg")
                .bio("Tutora do Rex").cidade("Salvador").roles(Set.of(new RolesEntity(role))).build();
        when(userRepository.findByEmail(email)).thenReturn(Optional.of(user));
        return user;
    }

    @Test
    void excluirConta_tutor_anonimizaEApagaOsDadosPessoais() {
        Users tutor = usuario("bianca@email.com", "ROLE_TUTOR");
        when(passwordEncoder.matches("123456", "hash")).thenReturn(true);
        when(passwordEncoder.encode(anyString())).thenReturn("hash-aleatorio");
        PostModel post = new PostModel();
        post.setTexto("Rex no parque");
        post.setFotos(new ArrayList<>(List.of("/uploads/comunidade/p1.jpg")));
        when(postRepository.findByAutor_Id(7L)).thenReturn(List.of(post));
        PetModel pet = new PetModel();
        pet.setFotoUrl("/uploads/pets/rex.jpg");
        pet.setAlergias("Frango");
        pet.setCuidados("Tem medo do secador");
        pet.setPesoKg(12.0);
        pet.getVacinas().add(new VacinaPet());
        when(petRepository.findByTutor_Id(7L)).thenReturn(List.of(pet));

        service.excluirConta("bianca@email.com", "123456", null);

        assertThat(tutor.getNome()).isEqualTo("Conta excluída");
        assertThat(tutor.getEmail()).isEqualTo("excluida-7@zoop.invalid");
        assertThat(tutor.getSenha()).isEqualTo("hash-aleatorio");
        assertThat(tutor.getFotoUrl()).isNull();
        assertThat(tutor.getBio()).isNull();
        assertThat(tutor.getCidade()).isNull();
        assertThat(tutor.isEnabled()).isFalse();
        assertThat(tutor.getExcluidoEm()).isNotNull();
        assertThat(post.getStatus()).isEqualTo(ConteudoStatus.REMOVIDO);
        assertThat(post.getTexto()).isEmpty();
        assertThat(post.getFotos()).isEmpty();
        assertThat(pet.getFotoUrl()).isNull();
        assertThat(pet.getAlergias()).isNull();
        assertThat(pet.getCuidados()).isNull();
        assertThat(pet.getPesoKg()).isNull();
        assertThat(pet.getVacinas()).isEmpty();
        verify(arquivoService).removerPorUrl("/uploads/comunidade/p1.jpg");
        verify(arquivoService).removerPorUrl("/uploads/pets/rex.jpg");
        verify(arquivoService).removerPorUrl("/uploads/usuarios/u7.jpg");
        verify(appointmentService).cancelarFuturosDe(tutor);
        verify(appointmentService).apagarEnderecosDe(tutor);
        verify(comentarioRepository).apagarDoAutor(7L);
        verify(seguidorRepository).apagarDoUsuario(7L);
        verify(notificacaoRepository).apagarTodas(7L);
        verify(favoritoRepository).apagarDoUsuario(7L);
        verify(grupoService).sairDeTodos(tutor);
        verify(stripe, never()).cancelarAssinatura(anyString());
    }

    @Test
    void excluirConta_profissionalPagando_cancelaAMensalidadeNoStripe() {
        Users profissional = usuario("clinica@petfeliz.com", "ROLE_PROFISSIONAL");
        PrestadorModel prestador = new PrestadorModel();
        prestador.setNome("Clínica Pet Feliz");
        prestador.setTelefone("71 99999-0000");
        prestador.setStripeSubscriptionId("sub_123");
        prestador.setAssinaturaStatus(AssinaturaStatus.ATIVA);
        prestador.setDocumento("11222333000181");
        prestador.setCrmv("12345");
        prestador.setCnpjRazaoSocial("PET FELIZ LTDA");
        profissional.setPrestador(prestador);
        when(passwordEncoder.matches("123456", "hash")).thenReturn(true);
        when(stripe.ativo()).thenReturn(true);

        service.excluirConta("clinica@petfeliz.com", "123456", null);

        verify(stripe).cancelarAssinatura("sub_123");
        assertThat(prestador.getAssinaturaStatus()).isEqualTo(AssinaturaStatus.CANCELADA);
        assertThat(prestador.getNome()).isEqualTo("Conta excluída");
        assertThat(prestador.getTelefone()).isNull();
        assertThat(prestador.getDocumento()).isNull();
        assertThat(prestador.getCrmv()).isNull();
        assertThat(prestador.getCnpjRazaoSocial()).isNull();
    }

    @Test
    void excluirConta_falhaNoStripe_naoApagaNada() {
        Users profissional = usuario("clinica@petfeliz.com", "ROLE_PROFISSIONAL");
        PrestadorModel prestador = new PrestadorModel();
        prestador.setStripeSubscriptionId("sub_123");
        prestador.setAssinaturaStatus(AssinaturaStatus.EM_TESTE);
        profissional.setPrestador(prestador);
        when(passwordEncoder.matches("123456", "hash")).thenReturn(true);
        when(stripe.ativo()).thenReturn(true);
        doThrow(new BadRequestException("Stripe fora do ar")).when(stripe).cancelarAssinatura("sub_123");

        assertThatThrownBy(() -> service.excluirConta("clinica@petfeliz.com", "123456", null)).isInstanceOf(BadRequestException.class);

        assertThat(profissional.getEmail()).isEqualTo("clinica@petfeliz.com");
        verify(appointmentService, never()).cancelarFuturosDe(any());
    }

    @Test
    void excluirConta_comOGoogleDeOutraConta_recusa_eComOMesmo_exclui() {
        Users tutor = usuario("bianca@email.com", "ROLE_TUTOR");
        when(googleService.verificar("outra")).thenReturn(new GoogleService.Conta("outra@gmail.com", "Outra"));
        assertThatThrownBy(() -> service.excluirConta("bianca@email.com", null, "outra")).isInstanceOf(BadRequestException.class);
        assertThat(tutor.getNome()).isEqualTo("Bianca");

        when(googleService.verificar("mesma")).thenReturn(new GoogleService.Conta("bianca@email.com", "Bianca"));
        service.excluirConta("bianca@email.com", null, "mesma");
        assertThat(tutor.getNome()).isEqualTo("Conta excluída");
        verify(passwordEncoder, never()).matches(any(), any());
    }

    @Test
    void excluirConta_senhaErrada_recusaSemMexerNaConta() {
        Users tutor = usuario("bianca@email.com", "ROLE_TUTOR");
        when(passwordEncoder.matches("errada", "hash")).thenReturn(false);

        assertThatThrownBy(() -> service.excluirConta("bianca@email.com", "errada", null)).isInstanceOf(BadRequestException.class);

        assertThat(tutor.getNome()).isEqualTo("Bianca");
        verify(appointmentService, never()).cancelarFuturosDe(any());
    }

    @Test
    void excluirConta_admin_recusa() {
        usuario("admin@teste.local", "ROLE_ADMIN");

        assertThatThrownBy(() -> service.excluirConta("admin@teste.local", "qualquer", null)).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void trocarSenha_comASenhaAtualErrada_recusa_eComACerta_grava() {
        Users bianca = usuario("bianca@email.com", "ROLE_TUTOR");
        when(passwordEncoder.matches("errada", "hash")).thenReturn(false);
        assertThatThrownBy(() -> service.trocarSenha("bianca@email.com", "errada", null, "novasenha"))
                .isInstanceOf(BadRequestException.class);
        verify(userRepository, never()).save(any());

        when(passwordEncoder.matches("certa", "hash")).thenReturn(true);
        when(passwordEncoder.encode("novasenha")).thenReturn("novo-hash");
        service.trocarSenha("bianca@email.com", "certa", null, "novasenha");
        assertThat(bianca.getSenha()).isEqualTo("novo-hash");
    }

    @Test
    void trocarSenha_contaDoGoogle_confirmaPeloGoogle_ePassaATerSenha() {
        Users bianca = usuario("bianca@email.com", "ROLE_TUTOR");
        bianca.setSenhaDefinida(false);
        when(googleService.verificar("outra")).thenReturn(new GoogleService.Conta("outra@gmail.com", "Outra"));
        assertThatThrownBy(() -> service.trocarSenha("bianca@email.com", null, "outra", "novasenha"))
                .isInstanceOf(BadRequestException.class);

        when(googleService.verificar("mesma")).thenReturn(new GoogleService.Conta("bianca@email.com", "Bianca"));
        when(passwordEncoder.encode("novasenha")).thenReturn("novo-hash");
        service.trocarSenha("bianca@email.com", null, "mesma", "novasenha");
        assertThat(bianca.getSenha()).isEqualTo("novo-hash");
        assertThat(bianca.getSenhaDefinida()).isTrue();
    }
}
