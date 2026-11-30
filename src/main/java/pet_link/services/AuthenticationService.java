package pet_link.services;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import pet_link.config.TokenProvider;
import pet_link.dtos.LoginRequestDto;
import pet_link.dtos.RegisterRequestDto;
import pet_link.dtos.TokenResponseDto;
import pet_link.enums.UserRole;
import pet_link.exceptions.ResourceNotFoundException;
import pet_link.models.RolesEntity;
import pet_link.models.Users;
import pet_link.repositories.RolesRepository;
import pet_link.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pet_link.exceptions.BadRequestException;
import pet_link.exceptions.TooManyRequestsException;
import pet_link.utils.LimiteDeTentativas;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthenticationService {

    private final UserRepository userRepository;
    private final RolesRepository rolesRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final TokenProvider tokenProvider;
    private final GrupoService grupoService;
    private final GoogleService googleService;

    /** Cinco senhas erradas seguidas na mesma conta bloqueiam o login dela por 15 minutos. */
    private final LimiteDeTentativas senhasErradas = new LimiteDeTentativas(5, Duration.ofMinutes(15));

    /** Mesma validade usada pelo TokenProvider ao assinar o JWT. */
    @Value("${jwt.expiration}")
    private long expiration;

    /** Emite um token novo para quem já está autenticado (sessão deslizante enquanto o app está em uso). */
    public TokenResponseDto renovar(String email) {
        Users user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));
        // Conta desativada não renova a sessão: no máximo dura até o token atual expirar.
        if (!user.isEnabled()) throw new DisabledException("Conta desativada.");
        return new TokenResponseDto(tokenProvider.gerarToken(user), expiration);
    }

    @Transactional
    public void register(RegisterRequestDto registerRequestDto) throws BadRequestException {

        log.info("Tentando registrar usuário com email: {}", registerRequestDto.getEmail());

        // Sempre minúsculo, como no login e no cadastro de profissional: o teclado do celular costuma pôr a inicial maiúscula.
        String email = registerRequestDto.getEmail().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(email)) {
            log.warn("Tentativa de registro com email já existente: {}", registerRequestDto.getEmail());
            throw new BadRequestException("Usuário já cadastrado");
        }

        Users user = Users.builder()
                .nome(registerRequestDto.getNome())
                .email(email)
                .senha(passwordEncoder.encode(registerRequestDto.getSenha()))
                .roles(Set.of(roleTutor()))
                .termosAceitosEm(LocalDateTime.now())
                .build();

        userRepository.save(user);

        log.info("Usuário registrado com sucesso: {}", registerRequestDto.getEmail());
    }

    private RolesEntity roleTutor() {
        return rolesRepository.findByNome(UserRole.ROLE_TUTOR.name())
                .orElseGet(() -> {
                    log.info("Role ROLE_TUTOR não encontrada, criando nova");
                    return rolesRepository.save(
                            RolesEntity.builder()
                                    .nome(UserRole.ROLE_TUTOR.name())
                                    .build()
                    );
                });
    }

    /**
     * Entra com o Google. Se já existe conta com o mesmo e-mail (verificado pelo Google), entra nela, seja de tutor ou de
     * profissional. Se não existe, cria uma conta de tutor, desde que a pessoa tenha aceitado os termos na tela de cadastro.
     * Profissionais se cadastram pelo formulário (precisam de CPF/CNPJ) e depois podem entrar com o Google.
     */
    @Transactional
    public TokenResponseDto loginGoogle(String credencial, boolean aceitouTermos) {
        GoogleService.Conta conta = googleService.verificar(credencial);
        Users user = userRepository.findByEmail(conta.email()).orElse(null);
        if (user == null) {
            if (!aceitouTermos) {
                throw new ResourceNotFoundException("Não há conta na Zoop com este Gmail. Crie a sua em \"Criar conta\".");
            }
            user = userRepository.save(Users.builder()
                    .nome(conta.nome())
                    .email(conta.email())
                    .senha(passwordEncoder.encode(UUID.randomUUID().toString()))
                    .senhaDefinida(false)
                    .roles(Set.of(roleTutor()))
                    .termosAceitosEm(LocalDateTime.now())
                    .build());
            log.info("Conta de tutor {} criada pelo login com Google", user.getId());
        }
        if (!user.isEnabled()) throw new DisabledException("Conta desativada.");
        try {
            grupoService.garantirNosAvisos(user);
        } catch (RuntimeException e) {
            log.warn("Não foi possível incluir {} no grupo de avisos: {}", user.getId(), e.getMessage());
        }
        log.info("Login com Google realizado para o usuário {}", user.getId());
        return new TokenResponseDto(tokenProvider.gerarToken(user), expiration);
    }

    public TokenResponseDto login(LoginRequestDto dto) throws Exception {

        log.info("Tentativa de login para email: {}", dto.getEmail());

        // Por e-mail, e não só por IP: quem troca de IP a cada tentativa continua barrado na mesma conta.
        String conta = dto.getEmail().trim().toLowerCase(Locale.ROOT);
        if (senhasErradas.esgotado(conta)) {
            log.warn("Login bloqueado por excesso de senhas erradas para: {}", dto.getEmail());
            throw new TooManyRequestsException("Muitas tentativas com senha errada. Aguarde 15 minutos e tente de novo.");
        }

        try {
            Authentication authentication = authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(conta, dto.getSenha())
            );

            String token = tokenProvider.gerarToken(authentication);
            senhasErradas.limpar(conta);
            // Contas criadas depois do grupo de avisos entram nele aqui; uma falha nisso não impede o login.
            try {
                userRepository.findByEmail(conta).ifPresent(grupoService::garantirNosAvisos);
            } catch (RuntimeException e) {
                log.warn("Não foi possível incluir {} no grupo de avisos: {}", conta, e.getMessage());
            }

            log.info("Login realizado com sucesso para: {}", dto.getEmail());

            return new TokenResponseDto(token, expiration);

        } catch (BadCredentialsException e) {
            senhasErradas.registrar(conta);
            log.warn("Falha no login (credenciais inválidas) para: {}", dto.getEmail());
            throw e;
        } catch (Exception e) {
            log.error("Erro inesperado no login para: {}", dto.getEmail(), e);
            throw e;
        }
    }
}