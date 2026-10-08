package pet_link.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import pet_link.models.ArquivoModel;
import pet_link.repositories.ArquivoRepository;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ArquivoServiceTest {

    @Mock
    private ArquivoRepository repository;

    @InjectMocks
    private ArquivoService service;

    @TempDir
    Path uploads;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "uploadDir", uploads.toString());
        lenient().when(repository.save(any(ArquivoModel.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void salvar_gravaNoBancoEDevolveAUrl() {
        String url = service.salvar("pets", "7-123.png", new MockMultipartFile("file", "x.png", "image/png", new byte[] { 1, 2, 3 }));

        assertThat(url).isEqualTo("/uploads/pets/7-123.png");
        verify(repository).save(org.mockito.ArgumentMatchers.argThat(arquivo ->
                arquivo.getCaminho().equals("pets/7-123.png") && arquivo.getContentType().equals("image/png") && arquivo.getConteudo().length == 3));
    }

    @Test
    void ler_importaDoDiscoOQueAindaNaoEstaNoBanco() throws Exception {
        Files.createDirectories(uploads.resolve("pets"));
        Files.write(uploads.resolve("pets").resolve("antiga.jpg"), new byte[] { 9, 9 });
        when(repository.findById("pets/antiga.jpg")).thenReturn(Optional.empty());

        Optional<ArquivoModel> lido = service.ler("pets/antiga.jpg");

        assertThat(lido).isPresent();
        assertThat(lido.get().getConteudo()).containsExactly(9, 9);
        assertThat(lido.get().getContentType()).isEqualTo("image/jpeg");
        verify(repository).save(any(ArquivoModel.class));
    }

    @Test
    void ler_naoSaiDaPastaDeUploads() throws Exception {
        Files.write(uploads.getParent().resolve("segredo-" + uploads.getFileName() + ".txt"), new byte[] { 1 });

        assertThat(service.ler("../segredo-" + uploads.getFileName() + ".txt")).isEmpty();
        assertThat(service.ler("/etc/hostname")).isEmpty();
        assertThat(service.ler("")).isEmpty();
        verify(repository, never()).findById(anyString());
        verify(repository, never()).save(any());
    }

    @Test
    void removerPorUrl_soApagaUrlsDeUploads() {
        service.removerPorUrl("/uploads/usuarios/u1-5.jpg");
        service.removerPorUrl("https://outro.site/foto.jpg");
        service.removerPorUrl(null);

        verify(repository).deleteById("usuarios/u1-5.jpg");
    }
}
