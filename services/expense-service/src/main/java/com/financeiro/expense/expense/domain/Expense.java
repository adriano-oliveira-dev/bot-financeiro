package com.financeiro.expense.expense.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Representa um gasto pertencente a um usuario.
 *
 * <p>Esta classe pertence ao dominio e nao depende de JPA ou de detalhes do
 * WhatsApp. A mensagem de origem e identificada apenas pelo seu ID para que o
 * servico possa impedir registros duplicados posteriormente.</p>
 */
public record Expense(
        UUID id,
        String userId,
        BigDecimal amount,
        String category,
        String description,
        LocalDate expenseDate,
        PaymentMethod paymentMethod,
        String whatsappMessageId,
        Instant createdAt
) {

    public Expense {
        id = Objects.requireNonNull(id, "id is required");
        userId = requireText(userId, "userId");
        amount = normalizeAmount(amount);
        category = requireText(category, "category").toUpperCase(Locale.ROOT);
        description = normalizeOptionalText(description);
        expenseDate = Objects.requireNonNull(expenseDate, "expenseDate is required");
        paymentMethod = Objects.requireNonNull(paymentMethod, "paymentMethod is required");
        whatsappMessageId = requireText(whatsappMessageId, "whatsappMessageId");
        createdAt = Objects.requireNonNull(createdAt, "createdAt is required");
    }

    public static Expense create(
            String userId,
            BigDecimal amount,
            String category,
            String description,
            LocalDate expenseDate,
            PaymentMethod paymentMethod,
            String whatsappMessageId,
            Instant createdAt
    ) {
        return new Expense(
                UUID.randomUUID(),
                userId,
                amount,
                category,
                description,
                expenseDate,
                paymentMethod,
                whatsappMessageId,
                createdAt
        );
    }

    private static BigDecimal normalizeAmount(BigDecimal amount) {
        Objects.requireNonNull(amount, "amount is required");
        if (amount.signum() <= 0) {
            throw new IllegalArgumentException("amount must be greater than zero");
        }
        if (amount.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("amount must have at most two decimal places");
        }
        return amount.setScale(2);
    }

    private static String requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " is required");
        }
        return value.trim();
    }

    private static String normalizeOptionalText(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
