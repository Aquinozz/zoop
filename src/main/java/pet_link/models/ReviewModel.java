package pet_link.models;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Entity
@Table(name = "reviews")
public class ReviewModel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "tutor_id", nullable = false)
    private UserModel tutor;

    @ManyToOne
    @JoinColumn(name = "prestador_id", nullable = false)
    private PrestadorModel prestador;

    @Column(nullable = false)
    private Integer nota;

    private String comentario;
}