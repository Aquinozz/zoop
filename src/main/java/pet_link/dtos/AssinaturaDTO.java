package pet_link.dtos;

import pet_link.enums.AssinaturaStatus;

import java.time.LocalDateTime;

/**
 * Situação da mensalidade do profissional.
 *
 * @param validaAte        fim do teste grátis ou do período já pago
 * @param podeGerenciar    já existe cliente no Stripe, então o portal de pagamento pode ser aberto
 * @param cobrancaLigada   falso quando o Stripe não está configurado neste ambiente
 */
public record AssinaturaDTO(AssinaturaStatus status, boolean emDia, LocalDateTime validaAte, boolean cancelaNoFimDoPeriodo,
                            boolean podeGerenciar, boolean cobrancaLigada) {
}
