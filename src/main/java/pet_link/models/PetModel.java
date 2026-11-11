package pet_link.models;

import jakarta.persistence.*;
import org.hibernate.annotations.BatchSize;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@Entity
public class PetModel {

    @Id
    @GeneratedValue (strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nome;

    @Column(nullable = false)
    private String especie;

    private String raca;

    private Integer idade;

    private String fotoUrl;

    /** Ficha vista pelo profissional no agendamento. Tudo opcional. */
    private Double pesoKg;

    @Column(length = 300)
    private String alergias;

    @Column(length = 300)
    private String medicacao;

    /** Temperamento e cuidados no atendimento ("tem medo do secador"). */
    @Column(length = 500)
    private String cuidados;

    // Junto com o pet, em lote para não fazer uma consulta por pet. Quem lista pets por outra entidade
    // (agendamentos) precisa estar em transação: fora dela o Hibernate não chega a carregar a coleção.
    @ElementCollection(fetch = FetchType.EAGER)
    @BatchSize(size = 50)
    @CollectionTable(name = "pet_vacinas", joinColumns = @JoinColumn(name = "pet_id"))
    @OrderBy("data desc")
    private List<VacinaPet> vacinas = new ArrayList<>();

    @ManyToOne
    @JoinColumn(name = "tutor_id")
    private Users tutor;
}
