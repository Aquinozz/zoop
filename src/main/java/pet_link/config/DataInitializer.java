package pet_link.config;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import pet_link.enums.PrestadorType;
import pet_link.enums.UserRole;
import pet_link.models.PetModel;
import pet_link.models.PrestadorModel;
import pet_link.models.RolesEntity;
import pet_link.models.Users;
import pet_link.repositories.PetRepository;
import pet_link.repositories.PrestadorRepository;
import pet_link.repositories.RolesRepository;
import pet_link.repositories.UserRepository;

@RequiredArgsConstructor
@Component
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final RolesRepository rolesRepository;
    private final PetRepository petRepository;
    private final org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;
    private final PrestadorRepository prestadorRepository;

    @Override
    public void run(String... args) {

        for (UserRole roleEnum : UserRole.values()) {
            if (rolesRepository.findByNome(roleEnum.name()).isEmpty()) {
                RolesEntity novaRole = new RolesEntity();
                novaRole.setNome(roleEnum.name());
                rolesRepository.save(novaRole);
            }
        }

        if (userRepository.count() > 0) {
            return;
        }

        RolesEntity roleTutor = rolesRepository
                .findByNome(UserRole.ROLE_TUTOR.name())
                .orElseThrow(() -> new RuntimeException("ROLE_TUTOR não encontrada"));

        RolesEntity roleProfissional = rolesRepository
                .findByNome(UserRole.ROLE_PROFISSIONAL.name())
                .orElseThrow(() -> new RuntimeException("ROLE_PROFISSIONAL não encontrada"));

        Users tutor = new Users();
        tutor.setNome("Bianca");
        tutor.setEmail("bianca@email.com");
        tutor.setSenha(passwordEncoder.encode("123456"));
        tutor.getRoles().add(roleTutor);
        tutor = userRepository.save(tutor);

        PetModel pet = new PetModel();
        pet.setNome("Rex");
        pet.setEspecie("Cachorro");
        pet.setRaca("Labrador");
        pet.setIdade(3);
        pet.setTutor(tutor);
        petRepository.save(pet);

        Users usuarioPrestador = new Users();
        usuarioPrestador.setNome("Clínica Pet Feliz");
        usuarioPrestador.setEmail("clinica@petfeliz.com");
        usuarioPrestador.setSenha(passwordEncoder.encode("123456"));
        usuarioPrestador.getRoles().add(roleProfissional);
        usuarioPrestador = userRepository.save(usuarioPrestador);

        PrestadorModel prestador = new PrestadorModel();
        prestador.setNome("Clínica Pet Feliz");
        prestador.setType(PrestadorType.CLINICA_VETERINARIA);
        prestador.setDescricao("Atendimento veterinário completo");
        prestador.setCidade("Salvador");
        prestador.setBairro("Cajazeiras");
        prestador.setServicos("Consulta, Vacinação, Cirurgia, Banho e Tosa");
        prestador.setAvaliacaoMedia(0.0);
        prestador.setTelefone("71 98459613");
        prestador.setUser(usuarioPrestador);
        prestadorRepository.save(prestador);
    }
}