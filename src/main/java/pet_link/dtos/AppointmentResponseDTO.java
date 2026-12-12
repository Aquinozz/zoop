package pet_link.dtos;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AppointmentResponseDTO {

    private Long id;
    private LocalDateTime dataHora;
    private String status;
    private String servico;
    private Boolean atendimentoDomiciliar;
    private String enderecoAtendimento;
    private Double latitudeAtendimento;
    private Double longitudeAtendimento;
    private TutorResponseDTO tutor;
    private PetResponseDTO pet;
    private PrestadorResumoDTO prestador;
    private LocalDateTime dataHoraProposta;
    private String motivoProposta;
    private int duracaoMinutos;
    private String serie;
}