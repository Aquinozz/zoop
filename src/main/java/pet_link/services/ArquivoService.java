package pet_link.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import pet_link.models.ArquivoModel;
import pet_link.repositories.ArquivoRepository;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.Optional;

/** Guarda e entrega as imagens enviadas. Os caminhos são os mesmos das URLs: /uploads/{caminho}. */
@Slf4j
@Service
@RequiredArgsConstructor
public class ArquivoService {

    public static final String PREFIXO_URL = "/uploads/";

    private final ArquivoRepository repository;

    @Value("${app.upload-dir:./uploads}")
    private String uploadDir;

    /** Grava a imagem (já validada por ImagemUpload) e devolve a URL pública do caminho. */
    @Transactional
    public String salvar(String pasta, String nome, MultipartFile file) {
        try {
            return PREFIXO_URL + gravar(pasta + "/" + nome, file.getBytes()).getCaminho();
        } catch (IOException e) {
            log.error("Erro ao ler o arquivo enviado {}: {}", nome, e.getMessage(), e);
            throw new RuntimeException("Erro ao salvar arquivo.", e);
        }
    }

    /**
     * Lê do banco; se não estiver lá, procura no disco e importa. Assim as fotos enviadas antes de as
     * imagens irem para o banco continuam aparecendo onde o disco ainda existe.
     */
    @Transactional
    public Optional<ArquivoModel> ler(String caminho) {
        if (caminho == null || caminho.isBlank() || caminho.contains("..") || caminho.startsWith("/")) return Optional.empty();
        Optional<ArquivoModel> salvo = repository.findById(caminho);
        if (salvo.isPresent()) return salvo;

        Path base = Paths.get(uploadDir).toAbsolutePath().normalize();
        Path noDisco = base.resolve(caminho).normalize();
        if (!noDisco.startsWith(base) || !Files.isRegularFile(noDisco)) return Optional.empty();
        try {
            return Optional.of(gravar(caminho, Files.readAllBytes(noDisco)));
        } catch (IOException e) {
            log.warn("Não foi possível importar {} do disco: {}", caminho, e.getMessage());
            return Optional.empty();
        }
    }

    /** Apaga a imagem de uma URL /uploads/...; ignora valores nulos ou de fora. */
    @Transactional
    public void removerPorUrl(String url) {
        if (url != null && url.startsWith(PREFIXO_URL)) repository.deleteById(url.substring(PREFIXO_URL.length()));
    }

    private ArquivoModel gravar(String caminho, byte[] conteudo) {
        ArquivoModel arquivo = new ArquivoModel();
        arquivo.setCaminho(caminho);
        arquivo.setContentType(caminho.endsWith(".png") ? "image/png" : caminho.endsWith(".webp") ? "image/webp" : "image/jpeg");
        arquivo.setConteudo(conteudo);
        arquivo.setCriadoEm(LocalDateTime.now());
        return repository.save(arquivo);
    }
}
