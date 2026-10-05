package pet_link.utils;

import lombok.experimental.UtilityClass;
import org.springframework.web.multipart.MultipartFile;
import pet_link.exceptions.BadRequestException;

import java.io.IOException;
import java.io.InputStream;

/**
 * Validação dos uploads de imagem. O tipo é decidido pelos primeiros bytes do arquivo
 * (assinatura), nunca pelo nome ou pelo Content-Type enviados pelo cliente.
 */
@UtilityClass
public class ImagemUpload {

    private static final long TAMANHO_MAXIMO_BYTES = 5L * 1024 * 1024;

    /**
     * Garante que o arquivo é uma imagem JPEG, PNG ou WebP dentro do limite de tamanho.
     *
     * @return a extensão segura a usar no nome do arquivo salvo (".jpg", ".png" ou ".webp")
     */
    public static String validarEExtensao(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Envie um arquivo de imagem.");
        }
        if (file.getSize() > TAMANHO_MAXIMO_BYTES) {
            throw new BadRequestException("A imagem deve ter no máximo 5 MB.");
        }

        byte[] inicio = new byte[12];
        int lidos;
        try (InputStream in = file.getInputStream()) {
            lidos = in.readNBytes(inicio, 0, inicio.length);
        } catch (IOException e) {
            throw new BadRequestException("Não foi possível ler o arquivo enviado.");
        }

        if (lidos >= 3 && (inicio[0] & 0xFF) == 0xFF && (inicio[1] & 0xFF) == 0xD8 && (inicio[2] & 0xFF) == 0xFF) {
            return ".jpg";
        }
        if (lidos >= 8 && (inicio[0] & 0xFF) == 0x89 && inicio[1] == 'P' && inicio[2] == 'N' && inicio[3] == 'G'
                && inicio[4] == 0x0D && inicio[5] == 0x0A && inicio[6] == 0x1A && inicio[7] == 0x0A) {
            return ".png";
        }
        if (lidos >= 12 && inicio[0] == 'R' && inicio[1] == 'I' && inicio[2] == 'F' && inicio[3] == 'F'
                && inicio[8] == 'W' && inicio[9] == 'E' && inicio[10] == 'B' && inicio[11] == 'P') {
            return ".webp";
        }
        throw new BadRequestException("Formato não aceito. Envie uma imagem JPEG, PNG ou WebP.");
    }
}
