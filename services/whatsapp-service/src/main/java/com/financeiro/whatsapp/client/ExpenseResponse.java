package com.financeiro.whatsapp.client;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record ExpenseResponse(
        UUID id,
        String userId,
        BigDecimal amount,
        String category,
        String description,
        LocalDate expenseDate,
        String paymentMethod,
        String whatsappMessageId,
        Instant createdAt
) {
}
