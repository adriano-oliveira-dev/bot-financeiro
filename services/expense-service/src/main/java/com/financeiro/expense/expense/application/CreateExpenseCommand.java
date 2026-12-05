package com.financeiro.expense.expense.application;

import com.financeiro.expense.expense.domain.PaymentMethod;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateExpenseCommand(
        String userId,
        BigDecimal amount,
        String category,
        String description,
        LocalDate expenseDate,
        PaymentMethod paymentMethod,
        String whatsappMessageId
) {
}
