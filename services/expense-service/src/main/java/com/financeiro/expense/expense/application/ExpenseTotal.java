package com.financeiro.expense.expense.application;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ExpenseTotal(
        String userId,
        LocalDate startDate,
        LocalDate endDate,
        String category,
        BigDecimal total
) {
}
