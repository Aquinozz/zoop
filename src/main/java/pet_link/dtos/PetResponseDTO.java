package pet_link.dtos;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import pet_link.models.PetModel;
import pet_link.models.VacinaPet;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PetResponseDTO {

    private Long id;
    private String nome;
    private String especie;
    private String raca;
    private Integer idade;
    private String fotoUrl;
    private Double pesoKg;
    private String alergias;
    private String medicacao;
    private String cuidados;
    private List<VacinaPet> vacinas;
    private TutorResponseDTO tutor;

    public PetResponseDTO(PetModel pet) {
        if (pet != null) {
            this.id = pet.getId();
            this.nome = pet.getNome();
            this.especie = pet.getEspecie();
            this.raca = pet.getRaca();
            this.idade = pet.getIdade();
            this.fotoUrl = pet.getFotoUrl();
            this.pesoKg = pet.getPesoKg();
            this.alergias = pet.getAlergias();
            this.medicacao = pet.getMedicacao();
            this.cuidados = pet.getCuidados();
            this.vacinas = List.copyOf(pet.getVacinas());
            if (pet.getTutor() != null) {
                this.tutor = new TutorResponseDTO(pet.getTutor());
            }
        }
    }
}