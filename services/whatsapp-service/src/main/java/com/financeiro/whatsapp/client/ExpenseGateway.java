package com.financeiro.whatsapp.client;

import java.time.LocalDate;
import java.util.List;

public interface ExpenseGateway {
    ExpenseResponse createExpense(CreateExpenseRequest request);

    ExpenseTotalResponse getTotal(String userId, LocalDate startDate, LocalDate endDate, String category);

    List<CategoryTotal> getCategoryTotals(String userId, LocalDate startDate, LocalDate endDate);

    ExpenseReportPage getReport(String userId, LocalDate startDate, LocalDate endDate, String category, int page);
}
