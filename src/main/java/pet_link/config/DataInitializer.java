package pet_link.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import pet_link.enums.AppointmentStatus;
import pet_link.enums.PostTipo;
import pet_link.enums.PrestadorType;
import pet_link.enums.UserRole;
import pet_link.models.AppointmentModel;
import pet_link.models.HorarioDia;
import pet_link.models.PetModel;
import pet_link.models.PostModel;
import pet_link.models.PrecoServico;
import pet_link.models.PrestadorModel;
import pet_link.models.RolesEntity;
import pet_link.models.Users;
import pet_link.repositories.AppointmentRepository;
import pet_link.repositories.PetRepository;
import pet_link.repositories.PostRepository;
import pet_link.repositories.PrestadorRepository;
import pet_link.repositories.RolesRepository;
import pet_link.repositories.UserRepository;
import pet_link.utils.Disponibilidade;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import static java.time.DayOfWeek.FRIDAY;
import static java.time.DayOfWeek.MONDAY;
import static java.time.DayOfWeek.SATURDAY;
import static java.time.DayOfWeek.SUNDAY;

@RequiredArgsConstructor
@Component
@Slf4j
public class DataInitializer implements CommandLineRunner {

    private final UserRepository userRepository;
    private final RolesRepository rolesRepository;
    private final PetRepository petRepository;
    private final org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;
    private final PrestadorRepository prestadorRepository;
    private final PostRepository postRepository;
    private final AppointmentRepository appointmentRepository;

    @Value("${ADMIN_EMAIL:admin@petlink.com}")
    private String adminEmail;

    /** Sem valor padrão: uma senha escrita no código é pública. Vazia, o admin não é criado. */
    @Value("${ADMIN_PASSWORD:}")
    private String adminPassword;

    /** Acrescenta dias à semana de atendimento do profissional e refaz o texto do horário a partir dela. */
    private static void atende(PrestadorModel prestador, DayOfWeek de, DayOfWeek ate, int abre, int fecha) {
        for (int dia = de.getValue(); dia <= ate.getValue(); dia++) {
            prestador.getHorarios().add(new HorarioDia(DayOfWeek.of(dia), LocalTime.of(abre, 0), LocalTime.of(fecha, 0)));
        }
        prestador.setHorarioFuncionamento(Disponibilidade.texto(prestador.getHorarios()));
    }

    /**
     * Primeira hora cheia do dia, das 10h às 17h, sem outro atendimento a menos de 30 minutos (a mesma distância que o
     * agendamento exige entre dois atendimentos). Vazio se o dia estiver cheio.
     */
    private static Optional<LocalDateTime> primeiroHorarioLivre(LocalDateTime inicioDoDia, List<LocalDateTime> ocupados) {
        for (int hora = 10; hora <= 17; hora++) {
            LocalDateTime horario = inicioDoDia.withHour(hora);
            if (ocupados.stream().noneMatch(outro -> Math.abs(Duration.between(outro, horario).toMinutes()) < 30)) {
                return Optional.of(horario);
            }
        }
        return Optional.empty();
    }

    /** Profissional de demonstração; a agenda é uma função porque alguns têm a semana estruturada e outros só um texto. */
    private record Demo(String email, String nome, PrestadorType tipo, String descricao, String bairro, String servicos,
                        double nota, String telefone, double latitude, double longitude, Consumer<PrestadorModel> agenda) {
    }

    private static final List<Demo> PROFISSIONAIS_DEMO = List.of(
            new Demo("clinica@petfeliz.com", "Clínica Pet Feliz", PrestadorType.CLINICA_VETERINARIA,
                    "Atendimento veterinário completo com equipe especializada", "Cajazeiras",
                    "Consulta, Vacinação, Cirurgia, Banho e Tosa", 4.8, "71 98459613", -12.9027, -38.4411,
                    p -> { atende(p, MONDAY, FRIDAY, 8, 18); atende(p, SATURDAY, SATURDAY, 8, 13); }),
            new Demo("crechepetfeliz@email.com", "Creche Pet Feliz", PrestadorType.CRECHE_PET,
                    "Cuidamos do seu pet com amor enquanto você trabalha", "Pituba",
                    "Hospedagem diária, Passeio, Alimentação especial, Banho e Tosa", 4.5, "71 98765-4321", -13.0039, -38.4507,
                    p -> { atende(p, MONDAY, FRIDAY, 7, 19); atende(p, SATURDAY, SATURDAY, 8, 17); }),
            new Demo("petshoptopdog@email.com", "Pet Shop Top Dog", PrestadorType.PETSHOP,
                    "Tudo que seu pet precisa em um só lugar", "Barra",
                    "Banho e Tosa, Acessórios, Ração Premium, Farmácia Pet, Transporte", 4.2, "71 93333-2222", -13.0086, -38.5322,
                    p -> { atende(p, MONDAY, SATURDAY, 9, 20); atende(p, SUNDAY, SUNDAY, 10, 16); }),
            new Demo("drcarlos@vet.com", "Dr. Carlos Mendes", PrestadorType.VETERINARIO,
                    "Veterinário especialista em clínica de pequenos animais", "Rio Vermelho",
                    "Consulta, Vacinação, Check-up, Exames, Cirurgia", 4.9, "71 99999-1111", -12.9880, -38.5068,
                    p -> atende(p, MONDAY, FRIDAY, 8, 18)),
            new Demo("banhotosa@amigopet.com", "Banho & Tosa Amigo Pet", PrestadorType.BANHO_E_TOSA,
                    "Banho e tosa com produtos naturais e carinho", "Ondina",
                    "Banho, Tosa, Hidratação, Perfumaria Pet", 4.6, "71 98888-2222", -13.0012, -38.5089,
                    p -> atende(p, MONDAY, SATURDAY, 8, 18)),
            new Demo("joao@passeador.com", "João Passeador", PrestadorType.PASSEADOR,
                    "Passeios seguros e divertidos para seu cão", "Graça",
                    "Passeio individual, Passeio em grupo, Adestramento básico", 4.3, "71 97777-3333", -12.9855, -38.5120,
                    p -> atende(p, MONDAY, SUNDAY, 6, 20)),
            new Demo("maria@petsitter.com", "Maria Pet Sitter", PrestadorType.PET_SITTER,
                    "Cuido do seu pet na sua casa com todo carinho", "Barra",
                    "Visitas domiciliares, Alimentação, Medicação, Companhia", 4.7, "71 96666-4444", -13.0068, -38.5315,
                    p -> p.setHorarioFuncionamento("Seg a Dom: 24h (sob agendamento)")),
            new Demo("clinica@vidanimal.com", "Clínica Vida Animal", PrestadorType.CLINICA_VETERINARIA,
                    "Clínica 24h com emergência e internação", "Itaigara",
                    "Emergência 24h, Internação, Cirurgia, UTI, Exames", 4.4, "71 95555-5555", -12.9740, -38.4825,
                    p -> p.setHorarioFuncionamento("24 horas")),
            new Demo("meubicho@petshop.com", "Pet Shop Meu Bicho", PrestadorType.PETSHOP,
                    "Produtos naturais e alimentação saudável para pets", "Caminho das Árvores",
                    "Ração natural, Suplementos, Brinquedos, Acessórios, Banho", 4.1, "71 94444-6666", -12.9650, -38.4600,
                    p -> atende(p, MONDAY, SATURDAY, 10, 20)),
            new Demo("paradise@pet.com", "Creche & Hotel Pet Paradise", PrestadorType.CRECHE_PET,
                    "Hotel e creche de luxo para cães e gatos", "Stiep",
                    "Hospedagem, Creche, Spa, Adestramento, Transporte", 4.0, "71 93333-7777", -12.9800, -38.5000,
                    p -> atende(p, MONDAY, SUNDAY, 7, 22)),
            new Demo("drpedro@vet.com", "Dr. Pedro Santos", PrestadorType.VETERINARIO,
                    "Clínica geral e dermatologia veterinária", "Cabula",
                    "Consulta, Dermatologia, Vacinação, Exames laboratoriais", 3.9, "71 92222-8888", -12.9400, -38.4800,
                    p -> atende(p, MONDAY, FRIDAY, 9, 17)),
            new Demo("fofura@banhotosa.com", "Banho & Tosa Fofura", PrestadorType.BANHO_E_TOSA,
                    "Tosa criativa e banho relaxante para pets", "Pernambués",
                    "Banho, Tosa na tesoura, Tosa máquina, Hidratação", 3.8, "71 91111-9999", -12.9500, -38.4500,
                    p -> atende(p, MONDAY, SATURDAY, 8, 18)));

    /** Preço de exemplo de cada serviço dos demonstrativos, em reais. Serviço fora daqui fica "A combinar". */
    private static final Map<String, Integer> PRECOS_DEMO = Map.ofEntries(
            Map.entry("Consulta", 150), Map.entry("Vacinação", 90), Map.entry("Cirurgia", 800), Map.entry("Check-up", 220),
            Map.entry("Exames", 120), Map.entry("Exames laboratoriais", 140), Map.entry("Dermatologia", 180),
            Map.entry("Emergência 24h", 250), Map.entry("Internação", 300), Map.entry("UTI", 600),
            Map.entry("Banho e Tosa", 90), Map.entry("Banho", 60), Map.entry("Tosa", 70), Map.entry("Tosa na tesoura", 90),
            Map.entry("Tosa máquina", 65), Map.entry("Hidratação", 50), Map.entry("Perfumaria Pet", 20), Map.entry("Spa", 120),
            Map.entry("Hospedagem", 110), Map.entry("Hospedagem diária", 90), Map.entry("Creche", 70),
            Map.entry("Passeio", 40), Map.entry("Passeio individual", 45), Map.entry("Passeio em grupo", 30),
            Map.entry("Adestramento", 130), Map.entry("Adestramento básico", 120), Map.entry("Transporte", 35),
            Map.entry("Visitas domiciliares", 70), Map.entry("Alimentação", 30), Map.entry("Alimentação especial", 30),
            Map.entry("Medicação", 25), Map.entry("Companhia", 60), Map.entry("Acessórios", 25), Map.entry("Brinquedos", 20),
            Map.entry("Ração Premium", 120), Map.entry("Ração natural", 110), Map.entry("Suplementos", 60),
            Map.entry("Farmácia Pet", 30));
    private static final Set<String> POR_HORA_DEMO = Set.of("Passeio", "Passeio individual", "Passeio em grupo", "Companhia");

    private static void definirPrecosDemo(PrestadorModel prestador) {
        List<PrecoServico> precos = Disponibilidade.servicos(prestador).stream()
                .filter(PRECOS_DEMO::containsKey)
                .map(servico -> new PrecoServico(servico, BigDecimal.valueOf(PRECOS_DEMO.get(servico)), POR_HORA_DEMO.contains(servico)))
                .collect(Collectors.toCollection(ArrayList::new));
        prestador.setPrecos(precos);
        prestador.setPrecoMinimo(Disponibilidade.precoMinimo(precos));
    }

    @Override
    public void run(String... args) {
        // O login compara o e-mail em minúsculas.
        String adminEmail = this.adminEmail.trim().toLowerCase(java.util.Locale.ROOT);

        for (UserRole roleEnum : UserRole.values()) {
            if (rolesRepository.findByNome(roleEnum.name()).isEmpty()) {
                RolesEntity novaRole = new RolesEntity();
                novaRole.setNome(roleEnum.name());
                rolesRepository.save(novaRole);
            }
        }

        RolesEntity roleTutor = rolesRepository
                .findByNome(UserRole.ROLE_TUTOR.name())
                .orElseThrow(() -> new RuntimeException("ROLE_TUTOR não encontrada"));

        RolesEntity roleProfissional = rolesRepository
                .findByNome(UserRole.ROLE_PROFISSIONAL.name())
                .orElseThrow(() -> new RuntimeException("ROLE_PROFISSIONAL não encontrada"));

        RolesEntity roleAdmin = rolesRepository
                .findByNome(UserRole.ROLE_ADMIN.name())
                .orElseThrow(() -> new RuntimeException("ROLE_ADMIN não encontrada"));

        // Admin de acesso
        if (userRepository.findByEmail(adminEmail).isEmpty()) {
            if (adminPassword.isBlank()) {
                log.error("ADMIN_PASSWORD não definida: o administrador não foi criado. Defina a variável e reinicie.");
            } else {
                Users admin = new Users();
                admin.setNome("Administrador");
                admin.setEmail(adminEmail);
                admin.setSenha(passwordEncoder.encode(adminPassword));
                admin.getRoles().add(roleAdmin);
                userRepository.save(admin);
                log.info("Usuário admin criado com o e-mail de ADMIN_EMAIL.");
            }
        }

        // Tutor de teste
        if (userRepository.findByEmail("bianca@email.com").isEmpty()) {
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
        }

        for (Demo demo : PROFISSIONAIS_DEMO) {
            Optional<Users> existente = userRepository.findByEmail(demo.email());
            if (existente.isPresent()) {
                // Demonstrativos criados antes dos preços: recebem os de exemplo, desde que ninguém tenha posto preço ainda.
                PrestadorModel prestador = existente.get().getPrestador();
                if (prestador != null && prestador.getPrecoMinimo() == null) {
                    definirPrecosDemo(prestador);
                    prestadorRepository.save(prestador);
                }
                continue;
            }
            Users usuario = new Users();
            usuario.setNome(demo.nome());
            usuario.setEmail(demo.email());
            usuario.setSenha(passwordEncoder.encode("123456"));
            usuario.getRoles().add(roleProfissional);
            usuario = userRepository.save(usuario);

            PrestadorModel prestador = new PrestadorModel();
            prestador.setNome(demo.nome());
            prestador.setType(demo.tipo());
            prestador.setDescricao(demo.descricao());
            prestador.setCidade("Salvador");
            prestador.setBairro(demo.bairro());
            prestador.setServicos(demo.servicos());
            prestador.setAvaliacaoMedia(demo.nota());
            prestador.setTelefone(demo.telefone());
            demo.agenda().accept(prestador);
            definirPrecosDemo(prestador);
            prestador.setUser(usuario);
            prestador.setLatitude(demo.latitude());
            prestador.setLongitude(demo.longitude());
            prestadorRepository.save(prestador);
        }

        // Atendimento de demonstração de ontem, confirmado e não finalizado: o profissional só finaliza no dia, então
        // este mostra o caso que a equipe (admin) corrige. O fluxo de finalizar e avaliar usa o de hoje, logo abaixo.
        // Recriado a cada inicialização enquanto não houver outro assim (o anterior foi finalizado ou cancelado).
        // Fica no primeiro horário livre de ontem: sempre às 10h, o novo caía em cima do anterior a cada reinício e a
        // clínica ficava com vários atendimentos no mesmo horário. Com o dia cheio, não cria.
        Users tutorDemo = userRepository.findByEmail("bianca@email.com").orElse(null);
        Users clinicaDemo = userRepository.findByEmail("clinica@petfeliz.com").orElse(null);
        if (tutorDemo != null && clinicaDemo != null && !appointmentRepository.existsByTutor_IdAndPrestador_IdAndStatusAndDataHoraBefore(
                tutorDemo.getId(), clinicaDemo.getId(), AppointmentStatus.CONFIRMADO, LocalDateTime.now())) {
            LocalDateTime inicioDeOntem = LocalDate.now().minusDays(1).atStartOfDay();
            List<LocalDateTime> ocupados = appointmentRepository
                    .findByPrestador_IdAndDataHoraGreaterThanEqualAndDataHoraLessThan(clinicaDemo.getId(), inicioDeOntem, inicioDeOntem.plusDays(1))
                    .stream().map(AppointmentModel::getDataHora).toList();
            primeiroHorarioLivre(inicioDeOntem, ocupados).ifPresent(horario ->
                    petRepository.findByTutor_Id(tutorDemo.getId()).stream().findFirst().ifPresent(pet -> {
                        AppointmentModel passado = new AppointmentModel();
                        passado.setTutor(tutorDemo);
                        passado.setPrestador(clinicaDemo);
                        passado.setPet(pet);
                        passado.setServico("Consulta");
                        passado.setDataHora(horario);
                        passado.setStatus(AppointmentStatus.CONFIRMADO);
                        passado.setAtendimentoDomiciliar(false);
                        appointmentRepository.save(passado);
                    }));
        }

        // Atendimento confirmado para hoje, para o resumo "Hoje" do painel não abrir zerado e para mostrar o fluxo de
        // finalizar e avaliar a qualquer hora: fica na hora cheia anterior à inicialização (já passou, então dá para
        // finalizar; meia-noite se o servidor subir antes da 1h). Recriado enquanto a clínica não tiver atendimento no dia.
        LocalDateTime inicioDeHoje = LocalDate.now().atStartOfDay();
        if (tutorDemo != null && clinicaDemo != null && appointmentRepository
                .findByPrestador_IdAndDataHoraGreaterThanEqualAndDataHoraLessThan(clinicaDemo.getId(), inicioDeHoje, inicioDeHoje.plusDays(1))
                .isEmpty()) {
            petRepository.findByTutor_Id(tutorDemo.getId()).stream().findFirst().ifPresent(pet -> {
                AppointmentModel hoje = new AppointmentModel();
                hoje.setTutor(tutorDemo);
                hoje.setPrestador(clinicaDemo);
                hoje.setPet(pet);
                hoje.setServico("Vacinação");
                hoje.setDataHora(inicioDeHoje.withHour(Math.max(0, LocalDateTime.now().getHour() - 1)));
                hoje.setStatus(AppointmentStatus.CONFIRMADO);
                hoje.setAtendimentoDomiciliar(false);
                appointmentRepository.save(hoje);
            });
        }

        // Publicação inicial da comunidade, assinada pela equipe (sem membros ou interações de exemplo).
        Users equipe = userRepository.findByEmail(adminEmail).orElse(null);
        if (equipe != null && postRepository.count() == 0) {
            PostModel boasVindas = new PostModel();
            boasVindas.setAutor(equipe);
            boasVindas.setTipo(PostTipo.RELATO);
            boasVindas.setCriadoEm(java.time.LocalDateTime.now());
            boasVindas.setTexto("""
                    Boas-vindas à comunidade Zoop! Este é um espaço para compartilhar o dia a dia e as conquistas do seu pet, tirar dúvidas e trocar experiências.

                    Algumas regras: trate todos com respeito, não publique dados pessoais de outras pessoas e nada de propaganda ou spam. A comunidade não substitui o atendimento veterinário: em caso de urgência, procure um profissional.

                    Viu algo fora das regras? Use "Denunciar" na publicação e a equipe analisa.""");
            postRepository.save(boasVindas);
        }
    }
}
