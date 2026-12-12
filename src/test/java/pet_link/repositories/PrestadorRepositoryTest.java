package pet_link.repositories;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.PageRequest;
import pet_link.enums.AssinaturaStatus;
import pet_link.enums.PrestadorType;
import pet_link.models.PrestadorModel;
import pet_link.models.Users;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        // No H2 o esquema sai das entidades; as migrações são do Postgres e rodam no teste de contexto do CI.
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class PrestadorRepositoryTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PrestadorRepository prestadorRepository;

    @BeforeEach
    void setUp() {
        salvar("Antigo", null);
        salvar("Isento", AssinaturaStatus.ISENTO);
        salvar("Em teste", AssinaturaStatus.EM_TESTE);
        salvar("Ativo", AssinaturaStatus.ATIVA);
        salvar("Pendente", AssinaturaStatus.PENDENTE);
        salvar("Atrasado", AssinaturaStatus.ATRASADA);
        salvar("Cancelado", AssinaturaStatus.CANCELADA);
        // Em dia com a mensalidade, mas com a conta desativada pelo admin: também fica fora das listas públicas.
        salvar("Desativado", AssinaturaStatus.ATIVA);
        Users desativado = userRepository.findByEmail("desativado@test.com").orElseThrow();
        desativado.setAtivo(false);
        userRepository.save(desativado);
    }

    private void salvar(String nome, AssinaturaStatus status) {
        Users user = userRepository.save(Users.builder().nome(nome).email(nome.toLowerCase().replace(" ", "") + "@test.com").senha("x").build());
        PrestadorModel prestador = new PrestadorModel();
        prestador.setNome(nome);
        prestador.setType(PrestadorType.VETERINARIO);
        prestador.setAvaliacaoMedia(4.5);
        prestador.setLatitude(-12.97);
        prestador.setLongitude(-38.5);
        prestador.setAssinaturaStatus(status);
        prestador.setUser(user);
        prestadorRepository.save(prestador);
    }

    @Test
    void buscaPublica_soDevolveQuemEstaComAMensalidadeEmDia() {
        var publica = prestadorRepository.findAll(PrestadorSpecs.busca(null, null, null, null, null, true, false), PageRequest.of(0, 20));
        assertThat(publica.getContent()).extracting(PrestadorModel::getNome).containsExactly("Antigo", "Ativo", "Em teste", "Isento");

        var admin = prestadorRepository.findAll(PrestadorSpecs.busca(null, null, null, null, null, true, true), PageRequest.of(0, 20));
        assertThat(admin.getTotalElements()).isEqualTo(8);
    }

    @Test
    void precoMaximo_filtraEOrdenaPeloMenorPreco_comACombinarPorUltimo() {
        precoMinimo("Ativo", 120);
        precoMinimo("Isento", 60);
        precoMinimo("Em teste", 200);

        var ate150 = prestadorRepository.findAll(PrestadorSpecs.busca(null, null, null, null, null, new BigDecimal("150"), "preco", false), PageRequest.of(0, 20));
        assertThat(ate150.getContent()).extracting(PrestadorModel::getNome).containsExactly("Isento", "Ativo");

        var todos = prestadorRepository.findAll(PrestadorSpecs.busca(null, null, null, null, null, null, "preco", false), PageRequest.of(0, 20));
        assertThat(todos.getContent()).extracting(PrestadorModel::getNome).containsExactly("Isento", "Ativo", "Em teste", "Antigo");
    }

    private void precoMinimo(String nome, int valor) {
        PrestadorModel prestador = prestadorRepository.findAll().stream().filter(p -> p.getNome().equals(nome)).findFirst().orElseThrow();
        prestador.setPrecoMinimo(BigDecimal.valueOf(valor));
        prestadorRepository.save(prestador);
    }

    @Test
    void pertoDeMimEMaisBemAvaliados_tambemFiltram() {
        assertThat(prestadorRepository.findByBoundingBox(-13, -12, -39, -38)).extracting(PrestadorModel::getNome)
                .containsExactlyInAnyOrder("Antigo", "Isento", "Em teste", "Ativo");
        assertThat(prestadorRepository.findTopByAvaliacaoMediaDesc(20)).extracting(PrestadorModel::getNome)
                .containsExactlyInAnyOrder("Antigo", "Isento", "Em teste", "Ativo");
    }

    @Test
    void situacaoPorEmail_vaziaParaQuemNaoTemRegistro() {
        assertThat(prestadorRepository.findAssinaturaStatusPorEmail("pendente@test.com")).contains(AssinaturaStatus.PENDENTE);
        assertThat(prestadorRepository.findAssinaturaStatusPorEmail("antigo@test.com")).isEmpty();
        assertThat(prestadorRepository.findAssinaturaStatusPorEmail("ninguem@test.com")).isEmpty();
    }

    @Test
    void atendeNoDia_soQuemTemPeriodoNoDiaDaSemanaENaoBloqueouAData() {
        java.time.LocalDate sabado = java.time.LocalDate.of(2026, 12, 12);
        PrestadorModel ativo = prestadorRepository.findAll().stream().filter(p -> p.getNome().equals("Ativo")).findFirst().orElseThrow();
        ativo.getHorarios().add(new pet_link.models.HorarioDia(java.time.DayOfWeek.SATURDAY, java.time.LocalTime.of(8, 0), java.time.LocalTime.of(12, 0)));
        prestadorRepository.save(ativo);
        PrestadorModel isento = prestadorRepository.findAll().stream().filter(p -> p.getNome().equals("Isento")).findFirst().orElseThrow();
        isento.getHorarios().add(new pet_link.models.HorarioDia(java.time.DayOfWeek.SATURDAY, java.time.LocalTime.of(8, 0), java.time.LocalTime.of(12, 0)));
        isento.getDiasBloqueados().add(sabado);
        prestadorRepository.save(isento);
        PrestadorModel emTeste = prestadorRepository.findAll().stream().filter(p -> p.getNome().equals("Em teste")).findFirst().orElseThrow();
        emTeste.getHorarios().add(new pet_link.models.HorarioDia(java.time.DayOfWeek.MONDAY, java.time.LocalTime.of(8, 0), java.time.LocalTime.of(12, 0)));
        prestadorRepository.save(emTeste);

        var noSabado = prestadorRepository.findAll(PrestadorSpecs.busca(null, null, null, null, null, true, false)
                .and(PrestadorSpecs.atendeNoDia(sabado)), PageRequest.of(0, 20));
        assertThat(noSabado.getContent()).extracting(PrestadorModel::getNome).containsExactly("Ativo");
        assertThat(noSabado.getTotalElements()).isEqualTo(1);

        var noSabadoSeguinte = prestadorRepository.findAll(PrestadorSpecs.atendeNoDia(sabado.plusWeeks(1)), PageRequest.of(0, 20));
        assertThat(noSabadoSeguinte.getContent()).extracting(PrestadorModel::getNome).containsExactlyInAnyOrder("Ativo", "Isento");
    }
}
