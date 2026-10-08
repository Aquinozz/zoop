package pet_link.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Imagem enviada pelos usuários, guardada no banco para sobreviver aos deploys
 * (o disco do container é apagado a cada publicação).
 */
@Getter
@Setter
@Entity
@Table(name = "arquivos")
public class ArquivoModel {

    /** Caminho depois de /uploads/, por exemplo "pets/12-1700000000000.jpg". */
    @Id
    @Column(length = 200)
    private String caminho;

    @Column(nullable = false, length = 50)
    private String contentType;

    @Column(nullable = false, length = 6 * 1024 * 1024)
    private byte[] conteudo;

    @Column(nullable = false)
    private LocalDateTime criadoEm;
}
