package com.financeiro.expense.expense.domain;

/**
 * Forma utilizada pelo usuario para pagar uma despesa.
 *
 * <p>A forma de pagamento e separada da categoria do gasto. Por exemplo,
 * uma despesa pode ter a categoria {@code FOOD} e a forma de pagamento
 * {@code PIX}.</p>
 */
public enum PaymentMethod {
    CREDIT_CARD,
    DEBIT_CARD,
    CASH,
    PIX,
    OTHER
}
