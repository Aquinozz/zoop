package pet_link.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import pet_link.dtos.AtualizarPrestadorDto;
import pet_link.dtos.PrestadorResponseDTO;
import pet_link.exceptions.BadRequestException;
import pet_link.exceptions.ResourceNotFoundException;
import pet_link.models.HorarioServico;
import pet_link.models.PrestadorModel;
import pet_link.models.RolesEntity;
import pet_link.models.Users;
import pet_link.repositories.PrestadorRepository;
import pet_link.repositories.UserRepository;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PrestadorServiceTest {

    @Mock
    private PrestadorRepository prestadorRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ArquivoService arquivoService;

    @Mock
    private AssinaturaService assinaturaService;

    @Mock
    private RotaService rotaService;

    @Mock
    private CnpjService cnpjService;

    @Mock
    private pet_link.repositories.RolesRepository rolesRepository;

    @Mock
    private org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;

    @InjectMocks
    private PrestadorService service;

    private Users usuario;
    private PrestadorModel prestador;

    @BeforeEach
    void setUp() {
        usuario = Users.builder()
                .id(1L)
                .nome("Vet Teste")
                .email("vet@test.com")
                .senha("x")
                .roles(Set.of(new RolesEntity()))
                .build();
        prestador = new PrestadorModel();
        prestador.setId(5L);
        prestador.setUser(usuario);
        usuario.setPrestador(prestador);
    }

    private MockMultipartFile arquivo(String nome) {
        // A extensão salva vem da assinatura do conteúdo, então o conteúdo acompanha o nome.
        byte[] conteudo = nome.endsWith(".png")
                ? new byte[] { (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A }
                : new byte[] { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0, 0, 0 };
        return new MockMultipartFile("file", nome, "image/jpeg", conteudo);
    }

    @Test
    void uploadFoto_salvaArquivoComTimestampENovaUrl() {
        when(userRepository.findByEmail(usuario.getEmail())).thenReturn(Optional.of(usuario));
        when(arquivoService.salvar(eq("prestadores"), anyString(), any())).thenAnswer(inv -> "/uploads/prestadores/" + inv.getArgument(1));
        prestador.setFotoUrl("/uploads/prestadores/p5-1.jpg");

        var result = service.uploadFoto(usuario.getEmail(), arquivo("antiga.jpg"));

        assertThat(result.getFotoUrl()).startsWith("/uploads/prestadores/p5-").endsWith(".jpg");
        assertThat(result.getFotoUrl()).doesNotMatch(".*/p5\\.jpg");
        // A foto anterior sai do armazenamento para não acumular.
        verify(arquivoService).removerPorUrl("/uploads/prestadores/p5-1.jpg");
    }

    @Test
    void uploadBanner_salvaEmSubpastaBannersERetornaUrl() {
        when(userRepository.findByEmail(usuario.getEmail())).thenReturn(Optional.of(usuario));
        when(arquivoService.salvar(eq("prestadores/banners"), anyString(), any())).thenAnswer(inv -> "/uploads/prestadores/banners/" + inv.getArgument(1));

        var result = service.uploadBanner(usuario.getEmail(), arquivo("capa.png"));

        assertThat(result.getBannerUrl()).startsWith("/uploads/prestadores/banners/banner-5-").endsWith(".png");
    }

    @Test
    void removerBanner_limpaUrlEApagaArquivo() {
        when(userRepository.findByEmail(usuario.getEmail())).thenReturn(Optional.of(usuario));
        prestador.setBannerUrl("/uploads/prestadores/banners/banner-5-123.png");

        var result = service.removerBanner(usuario.getEmail());

        assertThat(result.getBannerUrl()).isNull();
        assertThat(prestador.getBannerUrl()).isNull();
        verify(arquivoService).removerPorUrl("/uploads/prestadores/banners/banner-5-123.png");
    }

    @Test
    void removerBanner_quandoNaoHaBanner_naoSalvaNovamente() {
        when(userRepository.findByEmail(usuario.getEmail())).thenReturn(Optional.of(usuario));

        var result = service.removerBanner(usuario.getEmail());

        assertThat(result.getBannerUrl()).isNull();
    }

    @Test
    void uploadBanner_quandoUsuarioSemPerfilPrestador_lancaBadRequest() {
        usuario.setPrestador(null);
        when(userRepository.findByEmail(usuario.getEmail())).thenReturn(Optional.of(usuario));

        assertThatThrownBy(() -> service.uploadBanner(usuario.getEmail(), arquivo("capa.png")))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void uploadBanner_quandoUsuarioInexistente_lancaNotFound() {
        when(userRepository.findByEmail("fantasma@test.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.uploadBanner("fantasma@test.com", arquivo("capa.png")))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void listarProximos_filtraPorRaioEOrdenaPorDistancia() {
        // Arrange: cria prestadores em distâncias diferentes
        var perto = new PrestadorModel();
        perto.setId(10L);
        perto.setLatitude(-12.97);
        perto.setLongitude(-38.50);
        var userPerto = Users.builder().id(20L).nome("Perto").email("perto@test.com").build();
        perto.setUser(userPerto);
        userPerto.setPrestador(perto);

        var longe = new PrestadorModel();
        longe.setId(20L);
        longe.setLatitude(-20.0);
        longe.setLongitude(-40.0);
        var userLonge = Users.builder().id(30L).nome("Longe").email("longe@test.com").build();
        longe.setUser(userLonge);
        userLonge.setPrestador(longe);

        // Centro em Salvador (-12.97, -38.50), raio 50 km
        when(prestadorRepository.findByBoundingBox(
                anyDouble(), anyDouble(), anyDouble(), anyDouble()))
                .thenReturn(List.of(perto, longe));

        // Act
        var resultado = service.listarProximos(-12.97, -38.50, 50.0);

        // Assert: apenas o prestador "perto" deve estar no raio, ordenado por distância
        assertThat(resultado).hasSize(1);
        assertThat(resultado.get(0).getNomePrestador()).isEqualTo("Perto");
        assertThat(resultado.get(0).getDistanciaKm()).isLessThan(50.0);
    }

    @Test
    void listarTopAvaliados_retornaOrdenadoPorAvaliacaoDescLimitado() {
        // Arrange
        var avaliacaoAlta = Users.builder()
                .id(100L)
                .nome("Top Vet")
                .email("top@test.com")
                .build();
        var prestadorAlta = new PrestadorModel();
        prestadorAlta.setAvaliacaoMedia(4.9);
        prestadorAlta.setUser(avaliacaoAlta);
        avaliacaoAlta.setPrestador(prestadorAlta);

        var avaliacaoMedia = Users.builder()
                .id(200L)
                .nome("Medio Vet")
                .email("medio@test.com")
                .build();
        var prestadorMedia = new PrestadorModel();
        prestadorMedia.setAvaliacaoMedia(3.5);
        prestadorMedia.setUser(avaliacaoMedia);
        avaliacaoMedia.setPrestador(prestadorMedia);

        var avaliacaoBaixa = Users.builder()
                .id(300L)
                .nome("Baixo Vet")
                .email("baixo@test.com")
                .build();
        var prestadorBaixa = new PrestadorModel();
        prestadorBaixa.setAvaliacaoMedia(2.1);
        prestadorBaixa.setUser(avaliacaoBaixa);
        avaliacaoBaixa.setPrestador(prestadorBaixa);

        when(prestadorRepository.findTopByAvaliacaoMediaDesc(2))
                .thenReturn(List.of(prestadorAlta, prestadorMedia));

        // Act
        var resultado = service.listarTopAvaliados(2);

        // Assert
        assertThat(resultado).hasSize(2);
        assertThat(resultado.get(0).getNomePrestador()).isEqualTo("Top Vet");
        assertThat(resultado.get(0).getAvaliacaoMedia()).isEqualTo(4.9);
        assertThat(resultado.get(1).getNomePrestador()).isEqualTo("Medio Vet");
        assertThat(resultado.get(1).getAvaliacaoMedia()).isEqualTo(3.5);
    }

    /** Com a localização no corpo o perfil não precisa geocodificar o bairro. */
    private AtualizarPrestadorDto perfilComLocalizacao() {
        AtualizarPrestadorDto dto = new AtualizarPrestadorDto();
        dto.setLatitude(-12.97);
        dto.setLongitude(-38.5);
        return dto;
    }

    @Test
    void atualizarPerfil_guardaOHorarioDosServicosEAOpcaoDeAtenderJuntos() {
        when(userRepository.findByEmail("vet@test.com")).thenReturn(Optional.of(usuario));
        AtualizarPrestadorDto dto = perfilComLocalizacao();
        dto.setServicos("Consulta, Banho e Tosa");
        dto.setAtendeServicosJuntos(true);
        dto.setHorariosPorServico(List.of(new HorarioServico("banho e tosa", DayOfWeek.TUESDAY, LocalTime.of(9, 0), LocalTime.of(12, 0))));

        PrestadorResponseDTO resposta = service.atualizarPerfil(dto, "vet@test.com");

        assertThat(prestador.isAtendeServicosJuntos()).isTrue();
        assertThat(resposta.getAtendeServicosJuntos()).isTrue();
        assertThat(resposta.getHorariosPorServico()).extracting(HorarioServico::getServico).containsExactly("Banho e Tosa");
        verify(prestadorRepository).save(prestador);
    }

    @Test
    void atualizarPerfil_servicoTiradoDaListaLevaJuntoOHorarioDele() {
        prestador.setServicos("Consulta, Banho e Tosa");
        prestador.getHorariosPorServico().add(new HorarioServico("Banho e Tosa", DayOfWeek.TUESDAY, LocalTime.of(9, 0), LocalTime.of(12, 0)));
        prestador.getHorariosPorServico().add(new HorarioServico("Consulta", DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(12, 0)));
        when(userRepository.findByEmail("vet@test.com")).thenReturn(Optional.of(usuario));
        AtualizarPrestadorDto dto = perfilComLocalizacao();
        dto.setServicos("Consulta");

        service.atualizarPerfil(dto, "vet@test.com");

        assertThat(prestador.getHorariosPorServico()).extracting(HorarioServico::getServico).containsExactly("Consulta");
    }

    @Test
    void atualizarPerfil_horarioDeServicoQueNaoExiste_lancaBadRequest() {
        when(userRepository.findByEmail("vet@test.com")).thenReturn(Optional.of(usuario));
        AtualizarPrestadorDto dto = perfilComLocalizacao();
        dto.setServicos("Consulta");
        dto.setHorariosPorServico(List.of(new HorarioServico("Tosa", DayOfWeek.TUESDAY, LocalTime.of(9, 0), LocalTime.of(12, 0))));

        assertThatThrownBy(() -> service.atualizarPerfil(dto, "vet@test.com"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Tosa");
    }

    private pet_link.dtos.PrestadorRequestDTO cadastro(pet_link.enums.PrestadorType tipo, String documento) {
        pet_link.dtos.PrestadorRequestDTO dto = new pet_link.dtos.PrestadorRequestDTO();
        dto.setType(tipo);
        dto.setNomePrestador("Clínica Teste");
        dto.setEmail("nova@test.com");
        dto.setSenha("123456");
        dto.setTelefone("11999999999");
        dto.setServicos("Consulta");
        dto.setCidade("São Paulo");
        dto.setBairro("Centro");
        dto.setLatitude(-23.5);
        dto.setLongitude(-46.6);
        dto.setAceitouTermos(true);
        dto.setDocumento(documento);
        return dto;
    }

    @Test
    void registrar_semDocumentoValido_lancaBadRequest() {
        assertThatThrownBy(() -> service.registrar(cadastro(pet_link.enums.PrestadorType.PASSEADOR, null)))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("CPF ou CNPJ");
        assertThatThrownBy(() -> service.registrar(cadastro(pet_link.enums.PrestadorType.PASSEADOR, "529.982.247-24")))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("CPF ou CNPJ");
    }

    @Test
    void registrar_veterinarioSemCrmv_lancaBadRequest() {
        pet_link.dtos.PrestadorRequestDTO dto = cadastro(pet_link.enums.PrestadorType.VETERINARIO, "529.982.247-25");
        dto.setCrmvUf("SP");
        assertThatThrownBy(() -> service.registrar(dto)).isInstanceOf(BadRequestException.class).hasMessageContaining("CRMV");
        dto.setCrmv("12345");
        dto.setCrmvUf("XX");
        assertThatThrownBy(() -> service.registrar(dto)).isInstanceOf(BadRequestException.class).hasMessageContaining("CRMV");
    }

    @Test
    void registrar_cnpjInativo_lancaBadRequest() {
        when(cnpjService.consultar("11222333000181")).thenReturn(Optional.of(new CnpjService.Dados("X", "BAIXADA", null, null)));
        assertThatThrownBy(() -> service.registrar(cadastro(pet_link.enums.PrestadorType.PETSHOP, "11.222.333/0001-81")))
                .isInstanceOf(BadRequestException.class).hasMessageContaining("BAIXADA");
    }

    private PrestadorModel registrarEGuardar(pet_link.dtos.PrestadorRequestDTO dto) {
        when(rolesRepository.findByNome(anyString())).thenReturn(Optional.of(new RolesEntity()));
        when(userRepository.save(any(Users.class))).thenAnswer(invocacao -> invocacao.getArgument(0));
        service.registrar(dto);
        org.mockito.ArgumentCaptor<PrestadorModel> salvo = org.mockito.ArgumentCaptor.forClass(PrestadorModel.class);
        verify(prestadorRepository).save(salvo.capture());
        return salvo.getValue();
    }

    @Test
    void registrar_comBrasilApiForaDoAr_cadastraSemOsDadosDoCnpj() {
        when(cnpjService.consultar("11222333000181")).thenReturn(Optional.empty());
        PrestadorModel salvo = registrarEGuardar(cadastro(pet_link.enums.PrestadorType.PETSHOP, "11.222.333/0001-81"));
        assertThat(salvo.getDocumento()).isEqualTo("11222333000181");
        assertThat(salvo.getCnpjSituacao()).isNull();
        assertThat(salvo.getVerificado()).isFalse();
    }

    @Test
    void registrar_clinicaComCnpjAtivo_guardaCrmvEOsDadosDaReceita() {
        when(cnpjService.consultar("11222333000181"))
                .thenReturn(Optional.of(new CnpjService.Dados("CLINICA LTDA", "ATIVA", 7500100L, "Atividades veterinárias")));
        pet_link.dtos.PrestadorRequestDTO dto = cadastro(pet_link.enums.PrestadorType.CLINICA_VETERINARIA, "11.222.333/0001-81");
        dto.setCrmv("12.345");
        dto.setCrmvUf("sp");
        PrestadorModel salvo = registrarEGuardar(dto);
        assertThat(salvo.getCrmv()).isEqualTo("12345");
        assertThat(salvo.getCrmvUf()).isEqualTo("SP");
        assertThat(salvo.getCnpjSituacao()).isEqualTo("ATIVA");
        assertThat(salvo.getCnpjCnae()).isEqualTo("7500100 Atividades veterinárias");
        assertThat(salvo.getCnpjRazaoSocial()).isEqualTo("CLINICA LTDA");
    }
}
