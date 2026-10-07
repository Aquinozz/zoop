package pet_link.enums;

/** Estado de uma publicação ou comentário da comunidade. */
public enum ConteudoStatus {
    PUBLICADO,
    /** Ocultado pela moderação; o autor continua vendo, com o motivo. */
    OCULTO,
    REMOVIDO
}
