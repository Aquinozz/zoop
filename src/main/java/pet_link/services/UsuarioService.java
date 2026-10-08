package pet_link.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import pet_link.dtos.MeResponseDto;
import pet_link.exceptions.BadRequestException;
import pet_link.exceptions.ResourceNotFoundException;
import pet_link.models.Users;
import pet_link.repositories.UserRepository;
import pet_link.utils.ImagemUpload;

@Slf4j
@Service
@RequiredArgsConstructor
public class UsuarioService {

    private final UserRepository userRepository;
    private final ArquivoService arquivoService;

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
}
