package com.financeiro.expense.expense.application;

import com.financeiro.expense.expense.domain.CategoryTotal;
import com.financeiro.expense.expense.domain.ExpenseReportPage;
import com.financeiro.expense.expense.domain.ExpenseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
public class GetExpenseTotalUseCase {

    private static final int REPORT_PAGE_SIZE = 20;

    private final ExpenseRepository expenseRepository;

    public GetExpenseTotalUseCase(ExpenseRepository expenseRepository) {
        this.expenseRepository = expenseRepository;
    }

    @Transactional(readOnly = true)
    public ExpenseTotal execute(GetExpenseTotalQuery query) {
        return new ExpenseTotal(
                query.userId(),
                query.startDate(),
                query.endDate(),
                query.category(),
                expenseRepository.sumAmountBy(
                        query.userId(),
                        query.startDate(),
                        query.endDate(),
                        query.category()
                )
        );
    }

    @Transactional(readOnly = true)
    public List<CategoryTotal> byCategory(String userId, LocalDate startDate, LocalDate endDate) {
        var query = new GetExpenseTotalQuery(userId, startDate, endDate, null);
        return expenseRepository.sumByCategory(query.userId(), query.startDate(), query.endDate());
    }

    @Transactional(readOnly = true)
    public ExpenseReportPage report(GetExpenseTotalQuery query, int page) {
        if (page < 1 || page > Integer.MAX_VALUE / REPORT_PAGE_SIZE) {
            throw new IllegalArgumentException("page is out of range");
        }
        return expenseRepository.findReport(query.userId(), query.startDate(), query.endDate(),
                query.category(), page - 1, REPORT_PAGE_SIZE);
    }
}
