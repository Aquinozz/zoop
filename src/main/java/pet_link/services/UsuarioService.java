package pet_link.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import pet_link.dtos.MeResponseDto;
import pet_link.enums.AssinaturaStatus;
import pet_link.enums.ConteudoStatus;
import pet_link.enums.UserRole;
import pet_link.exceptions.BadRequestException;
import pet_link.exceptions.ForbiddenException;
import pet_link.exceptions.ResourceNotFoundException;
import pet_link.models.PetModel;
import pet_link.models.PostModel;
import pet_link.models.PrestadorModel;
import pet_link.models.Users;
import pet_link.repositories.ComentarioRepository;
import pet_link.repositories.FavoritoRepository;
import pet_link.repositories.NotificacaoRepository;
import pet_link.repositories.PetRepository;
import pet_link.repositories.PostRepository;
import pet_link.repositories.SeguidorRepository;
import pet_link.repositories.UserRepository;
import pet_link.utils.ImagemUpload;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class UsuarioService {

    /** Nome mostrado no lugar de quem excluiu a conta, nas conversas e no histórico da outra parte. */
    public static final String NOME_CONTA_EXCLUIDA = "Conta excluída";

    /** Situações em que ainda há cobrança no Stripe; excluir a conta precisa encerrá-la. */
    private static final Set<AssinaturaStatus> COBRANDO = Set.of(AssinaturaStatus.EM_TESTE, AssinaturaStatus.ATIVA, AssinaturaStatus.ATRASADA);

    private final UserRepository userRepository;
    private final ArquivoService arquivoService;
    private final PasswordEncoder passwordEncoder;
    private final StripeGateway stripe;
    private final AppointmentService appointmentService;
    private final PostRepository postRepository;
    private final ComentarioRepository comentarioRepository;
    private final SeguidorRepository seguidorRepository;
    private final NotificacaoRepository notificacaoRepository;
    private final PetRepository petRepository;
    private final FavoritoRepository favoritoRepository;
    private final GrupoService grupoService;
    private final GoogleService googleService;

    @Transactional
    public MeResponseDto uploadFoto(String email, MultipartFile file) {
        log.info("Enviando foto de perfil do usuário {}", email);
        Users usuario = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));

        if (usuario.getPrestador() != null) {
            throw new BadRequestException("Profissionais alteram a foto pelo perfil profissional.");
        }
        String ext = ImagemUpload.validarEExtensao(file);
        String filename = "u" + usuario.getId() + "-" + System.currentTimeMillis() + ext;

        String fotoUrl = arquivoService.salvar("usuarios", filename, file);
        arquivoService.removerPorUrl(usuario.getFotoUrl());
        usuario.setFotoUrl(fotoUrl);
        userRepository.save(usuario);
        log.info("Foto do usuário {} salva em {}", usuario.getId(), usuario.getFotoUrl());

        return new MeResponseDto(usuario);
    }

    /**
     * Troca a senha confirmando a atual. Nas contas criadas pelo Google (sem senha conhecida), a confirmação é um
     * login novo com o Google; depois disso a conta passa a entrar também por e-mail e senha.
     */
    @Transactional
    public void trocarSenha(String email, String senhaAtual, String credencialGoogle, String novaSenha) {
        Users usuario = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));
        confirmarIdentidade(usuario, senhaAtual, credencialGoogle);
        usuario.setSenha(passwordEncoder.encode(novaSenha));
        usuario.setSenhaDefinida(true);
        userRepository.save(usuario);
        log.info("Senha alterada pelo usuário {}", usuario.getId());
    }

    /** A senha atual ou um token novo do Google com o mesmo e-mail da conta. */
    private void confirmarIdentidade(Users usuario, String senha, String credencialGoogle) {
        if (credencialGoogle != null && !credencialGoogle.isBlank()) {
            if (!googleService.verificar(credencialGoogle).email().equals(usuario.getEmail())) {
                throw new BadRequestException("Entre com o Google desta conta.");
            }
        } else if (senha == null || !passwordEncoder.matches(senha, usuario.getSenha())) {
            throw new BadRequestException("Senha incorreta.");
        }
    }

    /**
     * Exclusão da conta pelo titular (LGPD). Anonimiza em vez de apagar a linha: agendamentos, avaliações e
     * conversas também são da outra parte e continuam no histórico dela, agora com "Conta excluída".
     * Apaga fotos, ficha dos pets, publicações, comentários, seguidores, favoritos e notificações, e sai dos grupos; cancela os atendimentos por vir e a
     * mensalidade no Stripe. O login deixa de existir (e-mail e senha trocados), e o token atual para de valer.
     * Confirma com a senha ou, nas contas criadas pelo Google, com um login novo no Google da mesma conta.
     */
    // O texto e as fotos das mensagens ficam com a outra parte e só o nome some; a política de privacidade avisa isso.
    @Transactional
    public void excluirConta(String email, String senha, String credencialGoogle) {
        Users usuario = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));
        if (usuario.getRoles().stream().anyMatch(role -> UserRole.ROLE_ADMIN.name().equals(role.getNome()))) {
            throw new ForbiddenException("A conta de administrador não pode ser excluída por aqui.");
        }
        confirmarIdentidade(usuario, senha, credencialGoogle);

        PrestadorModel prestador = usuario.getPrestador();
        // Primeiro o Stripe: se falhar, nada é apagado e a pessoa tenta de novo, sem ficar sendo cobrada sem conta.
        if (prestador != null && prestador.getStripeSubscriptionId() != null && COBRANDO.contains(prestador.getAssinaturaStatus()) && stripe.ativo()) {
            stripe.cancelarAssinatura(prestador.getStripeSubscriptionId());
        }

        appointmentService.cancelarFuturosDe(usuario);
        appointmentService.apagarEnderecosDe(usuario);

        for (PostModel post : postRepository.findByAutor_Id(usuario.getId())) {
            post.getFotos().forEach(arquivoService::removerPorUrl);
            post.getFotos().clear();
            post.setTexto("");
            post.setMotivoModeracao(null);
            post.setStatus(ConteudoStatus.REMOVIDO);
        }
        comentarioRepository.apagarDoAutor(usuario.getId());
        seguidorRepository.apagarDoUsuario(usuario.getId());
        notificacaoRepository.apagarTodas(usuario.getId());
        favoritoRepository.apagarDoUsuario(usuario.getId());
        grupoService.sairDeTodos(usuario);

        // O nome do pet fica no histórico do profissional; a ficha (saúde e cuidados) sai.
        for (PetModel pet : petRepository.findByTutor_Id(usuario.getId())) {
            arquivoService.removerPorUrl(pet.getFotoUrl());
            pet.setFotoUrl(null);
            pet.setPesoKg(null);
            pet.setAlergias(null);
            pet.setMedicacao(null);
            pet.setCuidados(null);
            pet.getVacinas().clear();
        }

        if (prestador != null) {
            arquivoService.removerPorUrl(prestador.getFotoUrl());
            arquivoService.removerPorUrl(prestador.getBannerUrl());
            prestador.setNome(NOME_CONTA_EXCLUIDA);
            prestador.setFotoUrl(null);
            prestador.setBannerUrl(null);
            prestador.setDescricao(null);
            prestador.setTelefone(null);
            prestador.setBairro(null);
            prestador.setLatitude(null);
            prestador.setLongitude(null);
            prestador.setHorarioFuncionamento(null);
            prestador.setDocumento(null);
            prestador.setCrmv(null);
            prestador.setCrmvUf(null);
            prestador.setCnpjSituacao(null);
            prestador.setCnpjCnae(null);
            prestador.setCnpjRazaoSocial(null);
            prestador.setVerificacaoMotivo(null);
            if (COBRANDO.contains(prestador.getAssinaturaStatus())) prestador.setAssinaturaStatus(AssinaturaStatus.CANCELADA);
        }

        arquivoService.removerPorUrl(usuario.getFotoUrl());
        usuario.setNome(NOME_CONTA_EXCLUIDA);
        usuario.setEmail("excluida-" + usuario.getId() + "@zoop.invalid");
        usuario.setSenha(passwordEncoder.encode(UUID.randomUUID().toString()));
        usuario.setFotoUrl(null);
        usuario.setBio(null);
        usuario.setCidade(null);
        usuario.setMostrarPets(false);
        usuario.setAtivo(false);
        usuario.setExcluidoEm(LocalDateTime.now());
        log.info("Conta do usuário {} excluída pelo titular", usuario.getId());
    }
}
