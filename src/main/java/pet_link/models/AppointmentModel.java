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
    private UserModel tutor;

    @ManyToOne
    private PetModel pet;

    @ManyToOne
    private PrestadorModel prestador;

    @ManyToOne
    private ServiceModel servico;

    private LocalDateTime dataHora;

    @Enumerated(EnumType.STRING)
    private AppointmentStatus status;
}