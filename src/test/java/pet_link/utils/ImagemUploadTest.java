package pet_link.utils;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import pet_link.exceptions.BadRequestException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ImagemUploadTest {

    private MockMultipartFile arquivo(String nome, String tipo, byte[] conteudo) {
        return new MockMultipartFile("file", nome, tipo, conteudo);
    }

    @Test
    void aceitaJpegPngEWebpPeloConteudo() {
        byte[] jpeg = { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0 };
        byte[] png = { (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0 };
        byte[] webp = { 'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P' };

        assertThat(ImagemUpload.validarEExtensao(arquivo("a.jpg", "image/jpeg", jpeg))).isEqualTo(".jpg");
        assertThat(ImagemUpload.validarEExtensao(arquivo("a.png", "image/png", png))).isEqualTo(".png");
        assertThat(ImagemUpload.validarEExtensao(arquivo("a.webp", "image/webp", webp))).isEqualTo(".webp");
    }

    @Test
    void extensaoVemDoConteudoENaoDoNome() {
        byte[] png = { (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A };

        assertThat(ImagemUpload.validarEExtensao(arquivo("malicioso.html", "text/html", png))).isEqualTo(".png");
    }

    @Test
    void recusaHtmlESvgMesmoComNomeETipoDeImagem() {
        byte[] html = "<html><script>alert(1)</script></html>".getBytes();
        byte[] svg = "<svg xmlns=\"http://www.w3.org/2000/svg\"><script>alert(1)</script></svg>".getBytes();

        assertThatThrownBy(() -> ImagemUpload.validarEExtensao(arquivo("foto.jpg", "image/jpeg", html)))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> ImagemUpload.validarEExtensao(arquivo("foto.svg", "image/svg+xml", svg)))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void recusaArquivoVazioOuGrandeDemais() {
        byte[] grande = new byte[5 * 1024 * 1024 + 1];
        grande[0] = (byte) 0xFF;
        grande[1] = (byte) 0xD8;
        grande[2] = (byte) 0xFF;

        assertThatThrownBy(() -> ImagemUpload.validarEExtensao(arquivo("a.jpg", "image/jpeg", new byte[0])))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> ImagemUpload.validarEExtensao(arquivo("a.jpg", "image/jpeg", grande)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("5 MB");
    }
}
