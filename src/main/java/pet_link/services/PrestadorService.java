package pet_link.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import pet_link.dtos.AtualizarPrestadorDto;
import pet_link.dtos.LocalDTO;
import pet_link.dtos.PaginaDTO;
import pet_link.dtos.PrestadorRequestDTO;
import pet_link.dtos.PrestadorResponseDTO;
import pet_link.enums.PrestadorType;
import pet_link.enums.UserRole;
import pet_link.exceptions.BadRequestException;
import pet_link.exceptions.ResourceNotFoundException;
import pet_link.models.PrestadorModel;
import pet_link.models.RolesEntity;
import pet_link.models.Users;
import pet_link.repositories.PrestadorRepository;
import pet_link.repositories.PrestadorSpecs;
import pet_link.repositories.RolesRepository;
import pet_link.repositories.UserRepository;

import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class PrestadorService {

    private final PrestadorRepository prestadorRepository;
    private final UserRepository userRepository;
    private final RolesRepository rolesRepository;
    private final GeocodingService geocodingService;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.upload-dir:./uploads}")
    private String uploadDir;

    @Transactional
    public PrestadorResponseDTO criar(PrestadorRequestDTO dto) {
        log.info("Criando prestador: {}", dto.getNomePrestador());

        RolesEntity roleProfissional = rolesRepository.findByNome(UserRole.ROLE_PROFISSIONAL.name())
                .orElseThrow(() -> new ResourceNotFoundException("Role ROLE_PROFISSIONAL não encontrada no sistema."));

        String emailGerado = dto.getNomePrestador().toLowerCase().replace(" ", "") + "@email.com";

        if (userRepository.existsByEmail(emailGerado)) {
            throw new BadRequestException("Já existe um usuário cadastrado com o e-mail: " + emailGerado);
        }

        Users usuario = new Users();
        usuario.setNome(dto.getNomePrestador());
        usuario.setEmail(emailGerado);
        usuario.setSenha(passwordEncoder.encode("123456"));
        usuario.getRoles().add(roleProfissional);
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
        prestador.setUser(usuarioSalvo);

        geocodePrestador(prestador, dto.getCidade(), dto.getBairro(), dto.getLatitude(), dto.getLongitude());

        prestadorRepository.save(prestador);

        log.info("Prestador criado com sucesso. ID={} email={}", prestador.getId(), emailGerado);

        return new PrestadorResponseDTO(usuarioSalvo);
    }

    public PrestadorResponseDTO buscarPorId(Long id) {
        log.debug("Buscando prestador pelo usuário ID {}", id);
        Users profissional = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Profissional com ID " + id + " não foi encontrado."));

        boolean ehProfissional = profissional.getRoles().stream()
                .anyMatch(role -> role.getAuthority().equals(UserRole.ROLE_PROFISSIONAL.name()));

        if (!ehProfissional) {
            throw new BadRequestException("O usuário informado não possui permissões de um profissional cadastrado.");
        }

        return new PrestadorResponseDTO(profissional);
    }

    public List<PrestadorResponseDTO> listarTodosProfissionais() {
        return userRepository.findAllByRoleComPrestador(UserRole.ROLE_PROFISSIONAL.name()).stream()
                .map(PrestadorResponseDTO::new)
                .toList();
    }

    /** Busca pública paginada. Ordenações: relevancia (padrão, melhores notas primeiro), avaliacao, nome. */
    public PaginaDTO<PrestadorResponseDTO> buscar(String q, List<PrestadorType> tipos, String local, List<String> bairros,
                                                  Double notaMin, String ordem, int pagina, int tamanho) {
        Pageable pageable = PageRequest.of(Math.max(0, pagina), Math.min(Math.max(1, tamanho), 50));
        return PaginaDTO.de(
                prestadorRepository.findAll(
                        PrestadorSpecs.busca(q, tipos, local, bairros, notaMin, "nome".equalsIgnoreCase(ordem)), pageable),
                PrestadorResponseDTO::from);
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

        PrestadorModel prestador = usuario.getPrestador();
        if (prestador == null) {
            throw new BadRequestException("Usuário não possui perfil de prestador.");
        }

        if (dto.getTelefone() != null) prestador.setTelefone(dto.getTelefone());
        if (dto.getDescricao() != null) prestador.setDescricao(dto.getDescricao());
        if (dto.getCidade() != null) prestador.setCidade(dto.getCidade());
        if (dto.getBairro() != null) prestador.setBairro(dto.getBairro());
        if (dto.getServicos() != null) prestador.setServicos(dto.getServicos());
        if (dto.getHorarioFuncionamento() != null) prestador.setHorarioFuncionamento(dto.getHorarioFuncionamento());

        String cidade = dto.getCidade() != null ? dto.getCidade() : prestador.getCidade();
        String bairro = dto.getBairro() != null ? dto.getBairro() : prestador.getBairro();
        geocodePrestador(prestador, cidade, bairro, dto.getLatitude(), dto.getLongitude());

        prestadorRepository.save(prestador);
        log.info("Perfil do prestador {} atualizado com sucesso", email);
        return new PrestadorResponseDTO(usuario);
    }

    @Transactional
    public PrestadorResponseDTO uploadFoto(String email, MultipartFile file) {
        log.info("Enviando foto para o prestador {}", email);
        Users usuario = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));

        PrestadorModel prestador = validarPrestador(usuario);

        String ext = extensaoDe(file);
        String filename = "p" + prestador.getId() + "-" + System.currentTimeMillis() + ext;
        salvarArquivo(file, Paths.get(uploadDir).resolve("prestadores"), filename);

        prestador.setFotoUrl("/uploads/prestadores/" + filename);
        prestadorRepository.save(prestador);
        log.info("Foto do prestador {} salva em {}", prestador.getId(), prestador.getFotoUrl());

        return new PrestadorResponseDTO(usuario);
    }

    @Transactional
    public PrestadorResponseDTO uploadBanner(String email, MultipartFile file) {
        log.info("Enviando banner para o prestador {}", email);
        Users usuario = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));

        PrestadorModel prestador = validarPrestador(usuario);

        String ext = extensaoDe(file);
        String filename = "banner-" + prestador.getId() + "-" + System.currentTimeMillis() + ext;
        Path dir = Paths.get(uploadDir).resolve("prestadores").resolve("banners");
        salvarArquivo(file, dir, filename);

        prestador.setBannerUrl("/uploads/prestadores/banners/" + filename);
        prestadorRepository.save(prestador);
        log.info("Banner do prestador {} salvo em {}", prestador.getId(), prestador.getBannerUrl());

        return new PrestadorResponseDTO(usuario);
    }

    @Transactional
    public PrestadorResponseDTO removerBanner(String email) {
        log.info("Removendo banner do prestador {}", email);
        Users usuario = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));

        PrestadorModel prestador = validarPrestador(usuario);

        if (prestador.getBannerUrl() != null) {
            try {
                String nomeArquivo = Paths.get(prestador.getBannerUrl()).getFileName().toString();
                Files.deleteIfExists(Paths.get(uploadDir).resolve("prestadores").resolve("banners").resolve(nomeArquivo));
            } catch (IOException e) {
                log.warn("Não foi possível remover o arquivo de banner do disco: {}", e.getMessage());
            }
            prestador.setBannerUrl(null);
            prestadorRepository.save(prestador);
            log.info("Banner do prestador {} removido com sucesso", prestador.getId());
        }

        return new PrestadorResponseDTO(usuario);
    }

    private PrestadorModel validarPrestador(Users usuario) {
        PrestadorModel prestador = usuario.getPrestador();
        if (prestador == null) {
            throw new BadRequestException("Usuário não possui perfil de prestador.");
        }
        return prestador;
    }

    private String extensaoDe(MultipartFile file) {
        String originalName = file.getOriginalFilename();
        if (originalName != null && originalName.contains(".")) {
            return originalName.substring(originalName.lastIndexOf("."));
        }
        return "";
    }

    private void salvarArquivo(MultipartFile file, Path dir, String filename) {
        try {
            Files.createDirectories(dir);
            Files.copy(file.getInputStream(), dir.resolve(filename), StandardCopyOption.REPLACE_EXISTING);
            log.debug("Arquivo salvo: {}", dir.resolve(filename));
        } catch (IOException e) {
            log.error("Erro ao salvar arquivo {}: {}", filename, e.getMessage(), e);
            throw new RuntimeException("Erro ao salvar arquivo.", e);
        }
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
        return candidatos.stream()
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
    }

    @Transactional
    public int backfillCoords() {
        log.info("Iniciando backfill de coordenadas para prestadores sem geolocalização");
        List<PrestadorModel> semCoords = prestadorRepository.findByLatitudeIsNull();
        log.info("Encontrados {} prestadores sem coordenadas", semCoords.size());
        int atualizados = 0;

        for (PrestadorModel p : semCoords) {
            Optional<double[]> coords = geocodingService.geocode(p.getCidade(), p.getBairro());
            if (coords.isPresent()) {
                p.setLatitude(coords.get()[0]);
                p.setLongitude(coords.get()[1]);
                prestadorRepository.save(p);
                atualizados++;
                log.debug("Coordenadas atualizadas para prestador {}: lat={} lng={}", p.getId(), coords.get()[0], coords.get()[1]);
            } else {
                log.warn("Não foi possível geocodificar prestador {} (cidade={}, bairro={})", p.getId(), p.getCidade(), p.getBairro());
            }
        }

        log.info("Backfill concluído. {} prestadores atualizados", atualizados);
        return atualizados;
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