package com.financeiro.expense.expense.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record ExpenseReportPage(List<Entry> entries, boolean hasNext) {

    public record Entry(LocalDate expenseDate, String category, BigDecimal amount, PaymentMethod paymentMethod) {
    }
}
