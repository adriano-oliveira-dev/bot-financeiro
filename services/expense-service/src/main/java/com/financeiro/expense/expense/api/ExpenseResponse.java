package com.financeiro.expense.expense.api;

import com.financeiro.expense.expense.domain.Expense;
import com.financeiro.expense.expense.domain.PaymentMethod;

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
        PaymentMethod paymentMethod,
        String whatsappMessageId,
        Instant createdAt
) {

    static ExpenseResponse fromDomain(Expense expense) {
        return new ExpenseResponse(
                expense.id(),
                expense.userId(),
                expense.amount(),
                expense.category(),
                expense.description(),
                expense.expenseDate(),
                expense.paymentMethod(),
                expense.whatsappMessageId(),
                expense.createdAt()
        );
    }
}
