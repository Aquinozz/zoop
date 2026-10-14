package pet_link.models;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import pet_link.enums.AppointmentStatus;
import java.time.LocalDateTime;

@Entity
@Getter
@Setter
public class AppointmentModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "tutor_id")
    private Users tutor;

    @ManyToOne
    @JoinColumn(name = "pet_id")
    private PetModel pet;

    @ManyToOne
    @JoinColumn(name = "prestador_id")
    private Users prestador;

    private LocalDateTime dataHora;

    @Enumerated(EnumType.STRING)
    private AppointmentStatus status;

    @Column
    private String servico;

    private Boolean atendimentoDomiciliar;

    @Column(length = 300)
    private String enderecoAtendimento;

    /** Ponto marcado no mapa pelo tutor para o atendimento domiciliar. */
    private Double latitudeAtendimento;
    private Double longitudeAtendimento;

    /** Novo horário sugerido pelo profissional. Fica reservado até o tutor aceitar ou escolher outro. */
    private LocalDateTime dataHoraProposta;

    @Column(length = 300)
    private String motivoProposta;
}