package com.financeiro.expense.expense.api;

import com.financeiro.expense.expense.application.ExpenseTotal;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ExpenseTotalResponse(
        String userId,
        LocalDate startDate,
        LocalDate endDate,
        String category,
        BigDecimal total
) {

    static ExpenseTotalResponse from(ExpenseTotal expenseTotal) {
        return new ExpenseTotalResponse(
                expenseTotal.userId(),
                expenseTotal.startDate(),
                expenseTotal.endDate(),
                expenseTotal.category(),
                expenseTotal.total()
        );
    }
}
