package pet_link.models;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import pet_link.enums.AppointmentStatus;
import pet_link.utils.DataUtils;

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

    private LocalDateTime dataHora;

    @Enumerated(EnumType.STRING)
    private AppointmentStatus status;
}