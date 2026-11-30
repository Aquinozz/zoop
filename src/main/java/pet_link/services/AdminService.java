package pet_link.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pet_link.dtos.AdminDTO;
import pet_link.dtos.PaginaDTO;
import pet_link.dtos.PrestadorResponseDTO;
import pet_link.enums.AppointmentStatus;
import pet_link.enums.AssinaturaStatus;
import pet_link.enums.ConteudoStatus;
import pet_link.enums.UserRole;
import pet_link.exceptions.BadRequestException;
import pet_link.exceptions.ForbiddenException;
import pet_link.exceptions.ResourceNotFoundException;
import pet_link.models.PrestadorModel;
import pet_link.models.Users;
import pet_link.repositories.AppointmentRepository;
import pet_link.repositories.DenunciaRepository;
import pet_link.repositories.PetRepository;
import pet_link.repositories.PostRepository;
import pet_link.repositories.PrestadorRepository;
import pet_link.repositories.PrestadorSpecs;
import pet_link.repositories.UserRepository;

import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminService {

    private static final int MAX_PAGINA = 50;

    private final UserRepository userRepository;
    private final PetRepository petRepository;
    private final AppointmentRepository appointmentRepository;
    private final PostRepository postRepository;
    private final DenunciaRepository denunciaRepository;
    private final PrestadorRepository prestadorRepository;
    private final PasswordEncoder passwordEncoder;
    private final NotificacaoService notificacaoService;
    private final PrestadorService prestadorService;

    @Transactional(readOnly = true)
    public AdminDTO.Resumo resumo() {
        return new AdminDTO.Resumo(
                userRepository.countByRoles_Nome(UserRole.ROLE_TUTOR.name()),
                userRepository.countByRoles_Nome(UserRole.ROLE_PROFISSIONAL.name()),
                petRepository.count(),
                appointmentRepository.count(),
                appointmentRepository.countByStatus(AppointmentStatus.AGENDADO),
                postRepository.countByStatus(ConteudoStatus.PUBLICADO),
                denunciaRepository.countByResolvidaEmIsNull());
    }

    /** Todos os profissionais, inclusive os que não estão com a mensalidade em dia, com a situação de cada um. */
    @Transactional(readOnly = true)
    public PaginaDTO<PrestadorResponseDTO> profissionais(String q, boolean pendentes, int page, int size) {
        Specification<PrestadorModel> busca = PrestadorSpecs.busca(q, null, null, null, null, true, true);
        // Aguardando a equipe: sem o selo, sem recusa e com a conta ainda existindo.
        if (pendentes) busca = busca.and((root, query, cb) -> cb.and(cb.isFalse(root.get("verificado")),
                cb.isNull(root.get("verificacaoRecusadaEm")), cb.isNull(root.get("user").get("excluidoEm"))));
        return PaginaDTO.de(
                prestadorRepository.findAll(busca,
                        PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGINA))),
                prestador -> {
                    PrestadorResponseDTO dto = PrestadorResponseDTO.from(prestador);
                    dto.setAssinaturaStatus(prestador.getAssinaturaStatus() == null ? AssinaturaStatus.ISENTO : prestador.getAssinaturaStatus());
                    dto.setVerificacao(PrestadorResponseDTO.Verificacao.de(prestador));
                    return dto;
                });
    }

    /** Concede ou retira o selo "Profissional verificado". */
    @Transactional
    public void definirVerificado(Long usuarioId, boolean verificado) {
        Users usuario = userRepository.findById(usuarioId).orElseThrow(() -> new ResourceNotFoundException("Profissional não encontrado."));
        if (usuario.getPrestador() == null) throw new ResourceNotFoundException("Profissional não encontrado.");
        usuario.getPrestador().setVerificado(verificado);
        if (verificado) {
            usuario.getPrestador().setVerificacaoRecusadaEm(null);
            usuario.getPrestador().setVerificacaoMotivo(null);
        }
        log.info("Selo de verificado do profissional {} {}", usuarioId, verificado ? "concedido" : "retirado");
    }

    /** Recusa o selo de verificado; o profissional continua atendendo e recebe o motivo como notificação. */
    @Transactional
    public void recusarVerificacao(Long usuarioId, String motivo) {
        Users usuario = userRepository.findById(usuarioId).orElseThrow(() -> new ResourceNotFoundException("Profissional não encontrado."));
        PrestadorModel prestador = usuario.getPrestador();
        if (prestador == null) throw new ResourceNotFoundException("Profissional não encontrado.");
        prestador.setVerificado(false);
        prestador.setVerificacaoRecusadaEm(LocalDateTime.now());
        prestador.setVerificacaoMotivo(motivo.trim());
        notificacaoService.notificar(usuario, "Não foi possível conceder o selo de verificado: " + motivo.trim(), "/profissional");
        log.info("Selo de verificado do profissional {} recusado", usuarioId);
    }

    /**
     * Desativa ou reativa uma conta. Desativada, ela não entra mais no site e, se for de um profissional,
     * sai da busca. O admin não desativa a própria conta nem a de outro admin.
     */
    @Transactional
    public void definirAtivo(String emailDoAdmin, Long usuarioId, boolean ativo) {
        Users alvo = userRepository.findById(usuarioId).orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));
        if (alvo.getRoles().stream().anyMatch(role -> UserRole.ROLE_ADMIN.name().equals(role.getNome()))) {
            throw new ForbiddenException("Contas de administrador não podem ser desativadas por aqui.");
        }
        if (alvo.getExcluidoEm() != null) throw new BadRequestException("Esta conta foi excluída pelo titular e não pode ser reativada.");
        alvo.setAtivo(ativo);
        log.info("Conta do usuário {} {} pelo admin {}", alvo.getId(), ativo ? "reativada" : "desativada", emailDoAdmin);
    }

    /**
     * Isenta o profissional da mensalidade ou passa a cobrá-lo. Só vale para quem não tem assinatura em
     * andamento no Stripe: isentar alguém que está pagando não cancelaria a cobrança dele.
     */
    @Transactional
    public void definirIsento(Long usuarioId, boolean isento) {
        Users usuario = userRepository.findById(usuarioId).orElseThrow(() -> new ResourceNotFoundException("Profissional não encontrado."));
        if (usuario.getPrestador() == null) throw new ResourceNotFoundException("Profissional não encontrado.");
        AssinaturaStatus atual = usuario.getPrestador().getAssinaturaStatus();
        if (atual == AssinaturaStatus.EM_TESTE || atual == AssinaturaStatus.ATIVA || atual == AssinaturaStatus.ATRASADA) {
            throw new BadRequestException("Este profissional tem uma assinatura em andamento no Stripe. Cancele-a por lá antes de mudar a isenção.");
        }
        usuario.getPrestador().setAssinaturaStatus(isento ? AssinaturaStatus.ISENTO : AssinaturaStatus.PENDENTE);
        log.info("Profissional {} {}", usuarioId, isento ? "isento da mensalidade" : "passou a ser cobrado");
    }

    /**
     * Recuperação de senha: o admin define uma senha nova e a repassa à pessoa, que é avisada no site.
     * Um admin não troca a senha de outro admin, só a própria.
     */
    @Transactional
    public void redefinirSenha(String emailDoAdmin, Long usuarioId, String novaSenha) {
        Users alvo = userRepository.findById(usuarioId).orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));
        boolean alvoEhAdmin = alvo.getRoles().stream().anyMatch(role -> UserRole.ROLE_ADMIN.name().equals(role.getNome()));
        if (alvoEhAdmin && !alvo.getEmail().equals(emailDoAdmin)) {
            throw new ForbiddenException("A senha de outro administrador não pode ser redefinida por aqui.");
        }
        alvo.setSenha(passwordEncoder.encode(novaSenha));
        alvo.setSenhaDefinida(true);
        log.info("Senha do usuário {} redefinida pelo admin {}", alvo.getId(), emailDoAdmin);
        if (!alvo.getEmail().equals(emailDoAdmin)) {
            notificacaoService.notificar(alvo, "Sua senha foi redefinida pela equipe Zoop. Se não foi você quem pediu, fale com a equipe.", "/comunidade/perfil/me");
        }
    }

    @Transactional
    public PrestadorResponseDTO editarProfissional(Long usuarioId, AdminDTO.EditarProfissional dto) {
        PrestadorResponseDTO atualizado = prestadorService.atualizarPorAdmin(usuarioId, dto);
        log.info("Dados do profissional {} corrigidos pelo admin", usuarioId);
        notificacaoService.notificar(userRepository.getReferenceById(usuarioId),
                "A equipe Zoop atualizou os dados do seu perfil profissional.", "/profissional/servicos");
        return atualizado;
    }

    /** Usuários por nome ou e-mail, em ordem alfabética. */
    @Transactional(readOnly = true)
    public PaginaDTO<AdminDTO.Usuario> usuarios(String q, int page, int size) {
        String termo = q == null ? "" : q.trim();
        return PaginaDTO.de(
                userRepository.findByNomeContainingIgnoreCaseOrEmailContainingIgnoreCase(termo, termo,
                        PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGINA), Sort.by("nome"))),
                AdminService::paraDTO);
    }

    private static AdminDTO.Usuario paraDTO(Users user) {
        String papel = user.getRoles().stream().map(role -> role.getNome().replace("ROLE_", "")).sorted().findFirst().orElse("");
        return new AdminDTO.Usuario(user.getId(), user.getNome(), user.getEmail(), papel, user.isEnabled());
    }
}
