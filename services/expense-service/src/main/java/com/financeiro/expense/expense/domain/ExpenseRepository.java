package com.financeiro.expense.expense.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Porta de persistencia utilizada pelo dominio financeiro. */
public interface ExpenseRepository {

    Expense save(Expense expense);

    Optional<Expense> findById(UUID id);

    Optional<Expense> findByWhatsappMessageId(String whatsappMessageId);

    boolean existsByWhatsappMessageId(String whatsappMessageId);

    BigDecimal sumAmountBy(
            String userId,
            LocalDate startDate,
            LocalDate endDate,
            String category
    );

    List<CategoryTotal> sumByCategory(String userId, LocalDate startDate, LocalDate endDate);

    ExpenseReportPage findReport(String userId, LocalDate startDate, LocalDate endDate,
                                 String category, int pageIndex, int pageSize);
}
