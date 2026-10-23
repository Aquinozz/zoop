package pet_link.enums;

/** Assunto de um aviso; a tela usa para escolher a cor (a mesma do status do atendimento). */
public enum NotificacaoTipo {
    /** Tutor pediu um agendamento. */
    PEDIDO,
    /** Tutor remarcou ou o profissional propôs outro horário. */
    REMARCACAO,
    /** Profissional confirmou ou o tutor aceitou o novo horário. */
    CONFIRMACAO,
    CONCLUSAO,
    CANCELAMENTO,
    /** Avisos que não são de atendimento: senha, comunidade, assinatura e avaliação. */
    OUTRO
}
