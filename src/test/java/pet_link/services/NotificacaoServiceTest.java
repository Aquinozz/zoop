package pet_link.services;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import pet_link.dtos.NotificacaoDTO;
import pet_link.enums.NotificacaoTipo;
import pet_link.models.NotificacaoModel;
import pet_link.models.Users;
import pet_link.repositories.NotificacaoRepository;
import pet_link.repositories.UserRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificacaoServiceTest {

    @Mock
    private NotificacaoRepository repository;
    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private NotificacaoService service;

    private final Users bianca = Users.builder().id(1L).nome("Bianca").email("bianca@email.com").senha("x").build();

    @Test
    void notificar_comTipo_gravaOTipo() {
        service.notificar(bianca, NotificacaoTipo.CONFIRMACAO, "Clínica Pet Feliz confirmou Consulta de 23/10 às 09:00.", "/tutor/agendamentos");

        verify(repository).save(argThat(n -> n.getTipo() == NotificacaoTipo.CONFIRMACAO
                && n.getDestinatario() == bianca && n.getLink().equals("/tutor/agendamentos")));
    }

    @Test
    void notificar_semTipo_ficaComoOutro() {
        service.notificar(bianca, "Sua senha foi redefinida pela equipe Zoop.", "/comunidade/perfil/me");

        verify(repository).save(argThat(n -> n.getTipo() == NotificacaoTipo.OUTRO));
    }

    @Test
    void notificar_tipoNulo_ficaComoOutro() {
        service.notificar(bianca, null, "Aviso.", "/");

        verify(repository).save(argThat(n -> n.getTipo() == NotificacaoTipo.OUTRO));
    }

    @Test
    void notificar_semDestinatario_naoGrava() {
        service.notificar(null, NotificacaoTipo.PEDIDO, "Aviso.", "/");

        verify(repository, never()).save(any(NotificacaoModel.class));
    }

    @Test
    void listar_devolveOTipoDoAviso() {
        NotificacaoModel aviso = new NotificacaoModel();
        aviso.setId(5L);
        aviso.setDestinatario(bianca);
        aviso.setTipo(NotificacaoTipo.CANCELAMENTO);
        aviso.setTexto("Clínica Pet Feliz cancelou Consulta de 23/10 às 09:00.");
        aviso.setLink("/tutor/agendamentos");
        aviso.setCriadaEm(LocalDateTime.now());
        when(userRepository.findByEmail(bianca.getEmail())).thenReturn(Optional.of(bianca));
        when(repository.findTop30ByDestinatario_IdOrderByCriadaEmDesc(1L)).thenReturn(List.of(aviso));

        List<NotificacaoDTO> avisos = service.listar(bianca.getEmail());

        assertThat(avisos).extracting(NotificacaoDTO::tipo).containsExactly(NotificacaoTipo.CANCELAMENTO);
        assertThat(avisos.get(0).lida()).isFalse();
    }
}
