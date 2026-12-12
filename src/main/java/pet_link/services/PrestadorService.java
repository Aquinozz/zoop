package pet_link.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import pet_link.dtos.AdminDTO;
import pet_link.dtos.AtualizarPrestadorDto;
import pet_link.dtos.LocalDTO;
import pet_link.dtos.PaginaDTO;
import pet_link.dtos.PrestadorRequestDTO;
import pet_link.dtos.PrestadorResponseDTO;
import pet_link.enums.PrestadorType;
import pet_link.enums.AssinaturaStatus;
import pet_link.enums.UserRole;
import pet_link.exceptions.BadRequestException;
import pet_link.exceptions.ResourceNotFoundException;
import pet_link.models.HorarioDia;
import pet_link.models.HorarioServico;
import pet_link.models.PrecoServico;
import pet_link.models.PrestadorModel;
import pet_link.models.RolesEntity;
import pet_link.models.Users;
import pet_link.repositories.PrestadorRepository;
import pet_link.repositories.PrestadorSpecs;
import pet_link.repositories.RolesRepository;
import pet_link.repositories.UserRepository;
import pet_link.utils.Disponibilidade;
import pet_link.utils.Documento;
import pet_link.utils.ImagemUpload;

import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class PrestadorService {

    private final PrestadorRepository prestadorRepository;
    private final UserRepository userRepository;
    private final RolesRepository rolesRepository;
    private final GeocodingService geocodingService;
    private final ArquivoService arquivoService;
    private final RotaService rotaService;
    private final AssinaturaService assinaturaService;
    private final PasswordEncoder passwordEncoder;
    private final CnpjService cnpjService;


    /** Cadastro feito pelo admin: o profissional entra isento da mensalidade e já verificado. */
    @Transactional
    public PrestadorResponseDTO criar(PrestadorRequestDTO dto) {
        return criar(dto, AssinaturaStatus.ISENTO, true, null, null);
    }

    /** Cadastro feito pelo próprio profissional: precisa assinar para ser liberado e começa sem o selo de verificado. */
    @Transactional
    public PrestadorResponseDTO registrar(PrestadorRequestDTO dto) {
        if (!Boolean.TRUE.equals(dto.getAceitouTermos())) {
            throw new BadRequestException("Aceite os termos de uso e a política de privacidade.");
        }
        return criar(dto, assinaturaService.statusInicial(), false, LocalDateTime.now(), verificar(dto));
    }

    /** O que o próprio profissional informa para a equipe conferir a aptidão, já validado. */
    private record Verificacao(String documento, String crmv, String crmvUf, CnpjService.Dados cnpj) {
        void aplicar(PrestadorModel prestador) {
            prestador.setDocumento(documento);
            prestador.setCrmv(crmv);
            prestador.setCrmvUf(crmvUf);
            if (cnpj != null) {
                prestador.setCnpjSituacao(cnpj.situacao());
                prestador.setCnpjCnae(cnpj.cnaeTexto());
                prestador.setCnpjRazaoSocial(cnpj.razaoSocial());
            }
        }
    }

    private static final Set<PrestadorType> EXIGEM_CRMV = Set.of(PrestadorType.VETERINARIO, PrestadorType.CLINICA_VETERINARIA);

    private Verificacao verificar(PrestadorRequestDTO dto) {
        String documento = Documento.soDigitos(dto.getDocumento());
        boolean cnpj = documento.length() == 14;
        if (cnpj ? !Documento.cnpjValido(documento) : !Documento.cpfValido(documento)) {
            throw new BadRequestException("Informe um CPF ou CNPJ válido.");
        }

        String crmv = null;
        String uf = null;
        if (EXIGEM_CRMV.contains(dto.getType())) {
            crmv = Documento.soDigitos(dto.getCrmv());
            uf = dto.getCrmvUf() == null ? "" : dto.getCrmvUf().trim().toUpperCase();
            if (crmv.isEmpty() || crmv.length() > 10 || !UFS.contains(uf)) {
                throw new BadRequestException("Informe o número do CRMV e o estado do registro.");
            }
        }

        CnpjService.Dados dados = null;
        if (cnpj) {
            dados = cnpjService.consultar(documento).orElse(null);
            if (dados != null && !dados.ativo()) {
                throw new BadRequestException("Este CNPJ não está ativo na Receita Federal (situação: " + dados.situacao() + ").");
            }
        }
        return new Verificacao(documento, crmv, uf, dados);
    }

    private static final Set<String> UFS = Set.of("AC", "AL", "AP", "AM", "BA", "CE", "DF", "ES", "GO", "MA", "MT", "MS", "MG",
            "PA", "PB", "PR", "PE", "PI", "RJ", "RN", "RS", "RO", "RR", "SC", "SP", "SE", "TO");

    private PrestadorResponseDTO criar(PrestadorRequestDTO dto, AssinaturaStatus assinatura, boolean verificado, LocalDateTime termosAceitosEm,
                                       Verificacao verificacao) {
        log.info("Criando prestador: {}", dto.getNomePrestador());

        RolesEntity roleProfissional = rolesRepository.findByNome(UserRole.ROLE_PROFISSIONAL.name())
                .orElseThrow(() -> new ResourceNotFoundException("Role ROLE_PROFISSIONAL não encontrada no sistema."));

        String email = dto.getEmail().trim().toLowerCase();

        if (userRepository.existsByEmail(email)) {
            throw new BadRequestException("Já existe um usuário cadastrado com o e-mail: " + email);
        }

        Users usuario = new Users();
        usuario.setNome(dto.getNomePrestador());
        usuario.setEmail(email);
        usuario.setSenha(passwordEncoder.encode(dto.getSenha()));
        usuario.getRoles().add(roleProfissional);
        usuario.setTermosAceitosEm(termosAceitosEm);
        Users usuarioSalvo = userRepository.save(usuario);

        PrestadorModel prestador = new PrestadorModel();
        prestador.setNome(dto.getNomePrestador());
        prestador.setType(dto.getType());
        prestador.setDescricao(dto.getDescricao());
        prestador.setCidade(dto.getCidade());
        prestador.setBairro(dto.getBairro());
        prestador.setServicos(dto.getServicos());
        prestador.setTelefone(dto.getTelefone());
        prestador.setAvaliacaoMedia(0.0);
        prestador.setAssinaturaStatus(assinatura);
        prestador.setVerificado(verificado);
        prestador.setUser(usuarioSalvo);
        if (verificacao != null) verificacao.aplicar(prestador);

        geocodePrestador(prestador, dto.getCidade(), dto.getBairro(), dto.getLatitude(), dto.getLongitude());

        prestadorRepository.save(prestador);

        log.info("Prestador criado com sucesso. ID={} email={}", prestador.getId(), email);

        return new PrestadorResponseDTO(usuarioSalvo);
    }

    @Transactional(readOnly = true)
    public PrestadorResponseDTO buscarPorId(Long id) {
        log.debug("Buscando prestador pelo usuário ID {}", id);
        Users profissional = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Profissional com ID " + id + " não foi encontrado."));

        boolean ehProfissional = profissional.getRoles().stream()
                .anyMatch(role -> role.getAuthority().equals(UserRole.ROLE_PROFISSIONAL.name()));

        if (!ehProfissional) {
            throw new BadRequestException("O usuário informado não possui permissões de um profissional cadastrado.");
        }

        PrestadorResponseDTO dto = new PrestadorResponseDTO(profissional);
        return profissional.getPrestador() != null ? dto.comDisponibilidade(profissional.getPrestador()) : dto;
    }

    public List<PrestadorResponseDTO> listarTodosProfissionais() {
        return userRepository.findAllByRoleComPrestador(UserRole.ROLE_PROFISSIONAL.name()).stream()
                .filter(user -> user.getPrestador() == null || user.getPrestador().recebeAtendimentos())
                .map(PrestadorResponseDTO::new)
                .toList();
    }

    /** Busca pública paginada. Ordenações: relevancia (padrão, melhores notas primeiro), avaliacao, nome. */
    public PaginaDTO<PrestadorResponseDTO> buscar(String q, List<PrestadorType> tipos, String local, List<String> bairros,
                                                  Double notaMin, BigDecimal precoMax, String ordem, LocalDate dia, int pagina, int tamanho) {
        Pageable pageable = PageRequest.of(Math.max(0, pagina), Math.min(Math.max(1, tamanho), 50));
        Specification<PrestadorModel> busca = PrestadorSpecs.busca(q, tipos, local, bairros, notaMin, precoMax, ordem, false);
        if (dia != null) busca = busca.and(PrestadorSpecs.atendeNoDia(dia));
        return PaginaDTO.de(prestadorRepository.findAll(busca, pageable), PrestadorResponseDTO::from);
    }

    public List<LocalDTO> listarLocais() {
        return prestadorRepository.findLocaisDistintos().stream()
                .map(linha -> new LocalDTO((String) linha[0], (String) linha[1]))
                .toList();
    }

    public List<PrestadorResponseDTO> listarTopAvaliados(int limit) {
        log.debug("Listando top {} prestadores avaliados", limit);
        return prestadorRepository.findTopByAvaliacaoMediaDesc(limit).stream()
                .map(PrestadorResponseDTO::from)
                .filter(Objects::nonNull)
                .toList();
    }

    @Transactional
    public PrestadorResponseDTO atualizarPerfil(AtualizarPrestadorDto dto, String email) {
        log.info("Atualizando perfil do prestador {}", email);
        Users usuario = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));

        if (usuario.getPrestador() == null) {
            throw new BadRequestException("Usuário não possui perfil de prestador.");
        }
        PrestadorResponseDTO resposta = atualizar(usuario, dto);
        log.info("Perfil do prestador {} atualizado com sucesso", email);
        return resposta;
    }

    /** O admin corrige nome, tipo e dados de contato e local; a agenda continua sendo do próprio profissional. */
    @Transactional
    public PrestadorResponseDTO atualizarPorAdmin(Long usuarioId, AdminDTO.EditarProfissional dto) {
        Users usuario = userRepository.findById(usuarioId)
                .filter(user -> user.getPrestador() != null)
                .orElseThrow(() -> new ResourceNotFoundException("Profissional não encontrado."));
        usuario.setNome(dto.nome().trim());
        usuario.getPrestador().setNome(dto.nome().trim());
        usuario.getPrestador().setType(dto.type());
        AtualizarPrestadorDto dados = new AtualizarPrestadorDto();
        dados.setTelefone(dto.telefone());
        dados.setDescricao(dto.descricao());
        dados.setCidade(dto.cidade());
        dados.setBairro(dto.bairro());
        dados.setServicos(dto.servicos());
        return atualizar(usuario, dados);
    }

    private PrestadorResponseDTO atualizar(Users usuario, AtualizarPrestadorDto dto) {
        PrestadorModel prestador = usuario.getPrestador();
        if (dto.getTelefone() != null) prestador.setTelefone(dto.getTelefone());
        if (dto.getDescricao() != null) prestador.setDescricao(dto.getDescricao());
        if (dto.getCidade() != null) prestador.setCidade(dto.getCidade());
        if (dto.getBairro() != null) prestador.setBairro(dto.getBairro());
        if (dto.getServicos() != null) prestador.setServicos(dto.getServicos());
        if (dto.getHorarioFuncionamento() != null) prestador.setHorarioFuncionamento(dto.getHorarioFuncionamento());
        if (dto.getHorarios() != null) {
            List<HorarioDia> semana = Disponibilidade.validar(dto.getHorarios());
            prestador.getHorarios().clear();
            prestador.getHorarios().addAll(semana);
            // Lista vazia volta ao estado "agenda não configurada" e preserva o texto que já existia.
            if (!semana.isEmpty()) prestador.setHorarioFuncionamento(Disponibilidade.texto(semana));
        }
        if (dto.getAtendeServicosJuntos() != null) prestador.setAtendeServicosJuntos(dto.getAtendeServicosJuntos());
        if (dto.getAntecedenciaCancelamentoHoras() != null) {
            prestador.setAntecedenciaCancelamentoHoras(dto.getAntecedenciaCancelamentoHoras() == 0 ? null : dto.getAntecedenciaCancelamentoHoras());
        }
        if (dto.getHorariosPorServico() != null) {
            List<HorarioServico> porServico = Disponibilidade.validarPorServico(dto.getHorariosPorServico(), Disponibilidade.servicos(prestador));
            prestador.getHorariosPorServico().clear();
            prestador.getHorariosPorServico().addAll(porServico);
        } else if (dto.getServicos() != null) {
            // Serviço tirado da lista leva junto o horário próprio dele.
            List<String> servicos = Disponibilidade.servicos(prestador);
            prestador.getHorariosPorServico().removeIf(horario -> servicos.stream().noneMatch(servico -> servico.equalsIgnoreCase(horario.getServico())));
        }
        if (dto.getPrecos() != null) {
            List<PrecoServico> precos = Disponibilidade.validarPrecos(dto.getPrecos(), Disponibilidade.servicos(prestador));
            prestador.getPrecos().clear();
            prestador.getPrecos().addAll(precos);
        } else if (dto.getServicos() != null) {
            // Serviço tirado da lista leva junto o preço dele.
            List<String> servicos = Disponibilidade.servicos(prestador);
            prestador.getPrecos().removeIf(preco -> servicos.stream().noneMatch(servico -> servico.equalsIgnoreCase(preco.getServico())));
        }
        prestador.setPrecoMinimo(Disponibilidade.precoMinimo(prestador.getPrecos()));
        if (dto.getDiasBloqueados() != null) {
            Set<LocalDate> bloqueios = Disponibilidade.validarBloqueios(dto.getDiasBloqueados());
            prestador.getDiasBloqueados().clear();
            prestador.getDiasBloqueados().addAll(bloqueios);
        }

        String cidade = dto.getCidade() != null ? dto.getCidade() : prestador.getCidade();
        String bairro = dto.getBairro() != null ? dto.getBairro() : prestador.getBairro();
        geocodePrestador(prestador, cidade, bairro, dto.getLatitude(), dto.getLongitude());

        prestadorRepository.save(prestador);
        return new PrestadorResponseDTO(usuario).comDisponibilidade(prestador);
    }

    @Transactional
    public PrestadorResponseDTO uploadFoto(String email, MultipartFile file) {
        log.info("Enviando foto para o prestador {}", email);
        Users usuario = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));

        PrestadorModel prestador = validarPrestador(usuario);

        String ext = ImagemUpload.validarEExtensao(file);
        String filename = "p" + prestador.getId() + "-" + System.currentTimeMillis() + ext;
        String fotoUrl = arquivoService.salvar("prestadores", filename, file);
        arquivoService.removerPorUrl(prestador.getFotoUrl());
        prestador.setFotoUrl(fotoUrl);
        prestadorRepository.save(prestador);
        log.info("Foto do prestador {} salva em {}", prestador.getId(), prestador.getFotoUrl());

        return new PrestadorResponseDTO(usuario).comDisponibilidade(usuario.getPrestador());
    }

    @Transactional
    public PrestadorResponseDTO uploadBanner(String email, MultipartFile file) {
        log.info("Enviando banner para o prestador {}", email);
        Users usuario = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));

        PrestadorModel prestador = validarPrestador(usuario);

        String ext = ImagemUpload.validarEExtensao(file);
        String filename = "banner-" + prestador.getId() + "-" + System.currentTimeMillis() + ext;
        String bannerUrl = arquivoService.salvar("prestadores/banners", filename, file);
        arquivoService.removerPorUrl(prestador.getBannerUrl());
        prestador.setBannerUrl(bannerUrl);
        prestadorRepository.save(prestador);
        log.info("Banner do prestador {} salvo em {}", prestador.getId(), prestador.getBannerUrl());

        return new PrestadorResponseDTO(usuario).comDisponibilidade(usuario.getPrestador());
    }

    @Transactional
    public PrestadorResponseDTO removerBanner(String email) {
        log.info("Removendo banner do prestador {}", email);
        Users usuario = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));

        PrestadorModel prestador = validarPrestador(usuario);

        if (prestador.getBannerUrl() != null) {
            arquivoService.removerPorUrl(prestador.getBannerUrl());
            prestador.setBannerUrl(null);
            prestadorRepository.save(prestador);
            log.info("Banner do prestador {} removido com sucesso", prestador.getId());
        }

        return new PrestadorResponseDTO(usuario).comDisponibilidade(usuario.getPrestador());
    }

    private PrestadorModel validarPrestador(Users usuario) {
        PrestadorModel prestador = usuario.getPrestador();
        if (prestador == null) {
            throw new BadRequestException("Usuário não possui perfil de prestador.");
        }
        return prestador;
    }


    public List<PrestadorResponseDTO> listarProximos(double lat, double lng, double raioKm) {
        log.debug("Buscando prestadores próximos: lat={} lng={} raio={}km", lat, lng, raioKm);
        // 1. Bounding box aproximado (1 deg lat ~ 111km; lon ajusta por cos(lat))
        double latDelta = raioKm / 111.0;
        double lngDelta = raioKm / (111.0 * Math.cos(Math.toRadians(lat)));
        double latMin = lat - latDelta, latMax = lat + latDelta;
        double lngMin = lng - lngDelta, lngMax = lng + lngDelta;

        // 2. Candidatos no bounding box (usa índice lat/lng)
        List<PrestadorModel> candidatos = prestadorRepository.findByBoundingBox(latMin, latMax, lngMin, lngMax);

        // 3. Haversine exato + filtro raio + ordenação em Java (poucos candidatos)
        List<PrestadorResponseDTO> proximos = candidatos.stream()
                .filter(p -> p.getLatitude() != null && p.getLongitude() != null)
                .map(p -> {
                    double distancia = calcularDistancia(
                            lat, lng,
                            p.getLatitude(),
                            p.getLongitude()
                    );
                    PrestadorResponseDTO dto = new PrestadorResponseDTO(p.getUser());
                    dto.setDistanciaKm(Math.round(distancia * 10.0) / 10.0);
                    return dto;
                })
                .filter(dto -> dto.getDistanciaKm() <= raioKm)
                .sorted(Comparator.comparingDouble(PrestadorResponseDTO::getDistanciaKm))
                .toList();

        // 4. Tempo de carro com trânsito (e distância pela rua) para os mais próximos, quando houver MAPBOX_TOKEN.
        rotaService.preencherTempoDeCarro(lat, lng, proximos);
        return proximos;
    }

    private void geocodePrestador(PrestadorModel prestador, String cidade, String bairro,
                                   Double latitude, Double longitude) {
        if (latitude != null && longitude != null) {
            prestador.setLatitude(latitude);
            prestador.setLongitude(longitude);
        } else {
            Optional<double[]> coords = geocodingService.geocode(cidade, bairro);
            coords.ifPresent(c -> {
                prestador.setLatitude(c[0]);
                prestador.setLongitude(c[1]);
            });
        }
    }

    private double calcularDistancia(double lat1, double lon1, double lat2, double lon2) {
        final double R = 6371;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return R * c;
    }
}