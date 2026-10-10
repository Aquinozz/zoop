package pet_link.enums;

/** Situação da mensalidade do profissional. */
public enum AssinaturaStatus {
    /** Não é cobrado: profissionais anteriores à cobrança, de demonstração ou cadastrados pelo admin. */
    ISENTO,
    /** Cadastrou-se e ainda não assinou. */
    PENDENTE,
    EM_TESTE,
    ATIVA,
    /** O Stripe não conseguiu cobrar (ou a assinatura está incompleta/pausada). */
    ATRASADA,
    CANCELADA;

    /** Em dia quem é isento, está no período de teste ou com a assinatura ativa. Nulo equivale a isento. */
    public static boolean emDia(AssinaturaStatus status) {
        return status == null || status == ISENTO || status == EM_TESTE || status == ATIVA;
    }

    /** Converte o status de assinatura do Stripe. */
    public static AssinaturaStatus doStripe(String status) {
        return switch (status == null ? "" : status) {
            case "trialing" -> EM_TESTE;
            case "active" -> ATIVA;
            case "canceled", "incomplete_expired" -> CANCELADA;
            // past_due, unpaid, incomplete, paused e qualquer status novo: sem pagamento confirmado.
            default -> ATRASADA;
        };
    }
}
