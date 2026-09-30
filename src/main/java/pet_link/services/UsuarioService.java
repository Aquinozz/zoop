package pet_link.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import pet_link.dtos.MeResponseDto;
import pet_link.exceptions.BadRequestException;
import pet_link.exceptions.ResourceNotFoundException;
import pet_link.models.Users;
import pet_link.repositories.UserRepository;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

@Slf4j
@Service
@RequiredArgsConstructor
public class UsuarioService {

    private final UserRepository userRepository;

    @Value("${app.upload-dir:./uploads}")
    private String uploadDir;

    @Transactional
    public MeResponseDto uploadFoto(String email, MultipartFile file) {
        log.info("Enviando foto de perfil do usuário {}", email);
        Users usuario = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuário não encontrado."));

        if (usuario.getPrestador() != null) {
            throw new BadRequestException("Profissionais alteram a foto pelo perfil profissional.");
        }
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Envie um arquivo de imagem.");
        }

        String nomeOriginal = file.getOriginalFilename();
        String ext = nomeOriginal != null && nomeOriginal.contains(".")
                ? nomeOriginal.substring(nomeOriginal.lastIndexOf("."))
                : "";
        String filename = "u" + usuario.getId() + "-" + System.currentTimeMillis() + ext;

        try {
            Path dir = Paths.get(uploadDir).resolve("usuarios");
            Files.createDirectories(dir);
            Files.copy(file.getInputStream(), dir.resolve(filename), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            log.error("Erro ao salvar foto do usuário {}: {}", usuario.getId(), e.getMessage(), e);
            throw new RuntimeException("Erro ao salvar arquivo.", e);
        }

        usuario.setFotoUrl("/uploads/usuarios/" + filename);
        userRepository.save(usuario);
        log.info("Foto do usuário {} salva em {}", usuario.getId(), usuario.getFotoUrl());

        return new MeResponseDto(usuario);
    }
}
