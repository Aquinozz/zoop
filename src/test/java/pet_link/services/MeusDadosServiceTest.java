package pet_link.services;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import pet_link.enums.AppointmentStatus;
import pet_link.models.AppointmentModel;
import pet_link.models.PetModel;
import pet_link.models.RolesEntity;
import pet_link.models.Users;
import pet_link.models.VacinaPet;
import pet_link.repositories.AppointmentRepository;
import pet_link.repositories.ComentarioRepository;
import pet_link.repositories.FavoritoRepository;
import pet_link.repositories.MembroRepository;
import pet_link.repositories.MensagemRepository;
import pet_link.repositories.NotificacaoRepository;
import pet_link.repositories.PetRepository;
import pet_link.repositories.PostRepository;
import pet_link.repositories.ReviewRepository;
import pet_link.repositories.SeguidorRepository;
import pet_link.repositories.UserRepository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MeusDadosServiceTest {

    @Mock private UserRepository userRepository;
    @Mock private PetRepository petRepository;
    @Mock private AppointmentRepository appointmentRepository;
    @Mock private ReviewRepository reviewRepository;
    @Mock private MensagemRepository mensagemRepository;
    @Mock private MembroRepository membroRepository;
    @Mock private PostRepository postRepository;
    @Mock private ComentarioRepository comentarioRepository;
    @Mock private SeguidorRepository seguidorRepository;
    @Mock private FavoritoRepository favoritoRepository;
    @Mock private NotificacaoRepository notificacaoRepository;

    @InjectMocks
    private MeusDadosService service;

    @Test
    @SuppressWarnings("unchecked")
    void exportaContaPetsEAgendamentos_semASenha() throws Exception {
        Users bianca = Users.builder().id(3L).nome("Bianca").email("bianca@email.com").senha("hash-secreto")
                .roles(Set.of(new RolesEntity("ROLE_TUTOR"))).build();
        PetModel thor = new PetModel();
        thor.setId(7L);
        thor.setNome("Thor");
        thor.setAlergias("Frango");
        VacinaPet v10 = new VacinaPet();
        v10.setNome("V10");
        v10.setData(LocalDate.of(2026, 3, 1));
        thor.getVacinas().add(v10);
        AppointmentModel consulta = new AppointmentModel();
        consulta.setId(11L);
        consulta.setDataHora(LocalDateTime.of(2026, 12, 1, 10, 0));
        consulta.setStatus(AppointmentStatus.FINALIZADO);
        consulta.setPet(thor);
        consulta.setTutor(bianca);

        when(userRepository.findByEmail("bianca@email.com")).thenReturn(Optional.of(bianca));
        when(petRepository.findByTutor_Id(3L)).thenReturn(List.of(thor));
        when(appointmentRepository.findByTutor_Id(3L)).thenReturn(List.of(consulta));
        when(notificacaoRepository.findByDestinatario_Id(eq(3L), any())).thenReturn(Page.empty());

        Map<String, Object> dados = service.exportar("bianca@email.com");

        assertThat((Map<String, Object>) dados.get("conta")).containsEntry("email", "bianca@email.com").doesNotContainKey("senha");
        assertThat(dados).doesNotContainKey("perfilProfissional");
        Map<String, Object> pet = ((List<Map<String, Object>>) dados.get("pets")).get(0);
        assertThat(pet).containsEntry("nome", "Thor").containsEntry("alergias", "Frango");
        assertThat(((List<Map<String, Object>>) dados.get("agendamentosComoTutor")).get(0)).containsEntry("pet", "Thor");

        String json = new ObjectMapper().registerModule(new JavaTimeModule()).writeValueAsString(dados);
        assertThat(json).doesNotContain("hash-secreto").contains("V10");
    }
}
