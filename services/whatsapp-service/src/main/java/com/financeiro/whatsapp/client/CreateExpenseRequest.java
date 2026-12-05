package com.financeiro.whatsapp.client;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateExpenseRequest(
        String userId,
        BigDecimal amount,
        String category,
        String description,
        LocalDate expenseDate,
        String paymentMethod,
        String whatsappMessageId
) {
}
