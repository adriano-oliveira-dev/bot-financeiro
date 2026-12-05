package com.financeiro.expense.expense.infrastructure.persistence;

import com.financeiro.expense.expense.domain.CategoryTotal;
import com.financeiro.expense.expense.domain.ExpenseReportPage;
import org.springframework.data.domain.PageRequest;
import com.financeiro.expense.expense.domain.Expense;
import com.financeiro.expense.expense.domain.ExpenseRepository;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class JpaExpenseRepositoryAdapter implements ExpenseRepository {

    private final SpringDataExpenseRepository repository;

    public JpaExpenseRepositoryAdapter(SpringDataExpenseRepository repository) {
        this.repository = repository;
    }

    @Override
    public Expense save(Expense expense) {
        ExpenseJpaEntity savedExpense = repository.saveAndFlush(ExpenseJpaEntity.fromDomain(expense));
        return savedExpense.toDomain();
    }

    @Override
    public Optional<Expense> findById(UUID id) {
        return repository.findById(id).map(ExpenseJpaEntity::toDomain);
    }

    @Override
    public Optional<Expense> findByWhatsappMessageId(String whatsappMessageId) {
        return repository.findByWhatsappMessageId(whatsappMessageId)
                .map(ExpenseJpaEntity::toDomain);
    }

    @Override
    public boolean existsByWhatsappMessageId(String whatsappMessageId) {
        return repository.existsByWhatsappMessageId(whatsappMessageId);
    }

    @Override
    public BigDecimal sumAmountBy(
            String userId,
            LocalDate startDate,
            LocalDate endDate,
            String category
    ) {
        return repository.sumAmountBy(userId, startDate, endDate, category)
                .setScale(2);
    }

    @Override
    public List<CategoryTotal> sumByCategory(String userId, LocalDate startDate, LocalDate endDate) {
        return repository.sumByCategory(userId, startDate, endDate);
    }

    @Override
    public ExpenseReportPage findReport(String userId, LocalDate startDate, LocalDate endDate,
                                        String category, int pageIndex, int pageSize) {
        var slice = repository.findReport(userId, startDate, endDate, category,
                PageRequest.of(pageIndex, pageSize));
        var entries = slice.getContent().stream()
                .map(row -> new ExpenseReportPage.Entry(
                        row.getExpenseDate(), row.getCategory(), row.getAmount(), row.getPaymentMethod()
                ))
                .toList();
        return new ExpenseReportPage(entries, slice.hasNext());
    }
}
