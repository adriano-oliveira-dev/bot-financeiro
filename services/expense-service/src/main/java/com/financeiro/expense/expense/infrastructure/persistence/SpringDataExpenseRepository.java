package com.financeiro.expense.expense.infrastructure.persistence;

import com.financeiro.expense.expense.domain.CategoryTotal;
import com.financeiro.expense.expense.domain.PaymentMethod;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SpringDataExpenseRepository extends JpaRepository<ExpenseJpaEntity, UUID> {

    Optional<ExpenseJpaEntity> findByWhatsappMessageId(String whatsappMessageId);

    boolean existsByWhatsappMessageId(String whatsappMessageId);

    @Query("""
            select coalesce(sum(expense.amount), 0)
            from ExpenseJpaEntity expense
            where expense.userId = :userId
              and expense.deletedAt is null
              and expense.expenseDate between :startDate and :endDate
              and (:category is null or expense.category = :category)
            """)
    BigDecimal sumAmountBy(
            @Param("userId") String userId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("category") String category
    );

    @Query("""
            select new com.financeiro.expense.expense.domain.CategoryTotal(expense.category, sum(expense.amount))
            from ExpenseJpaEntity expense
            where expense.userId = :userId
              and expense.deletedAt is null
              and expense.expenseDate between :startDate and :endDate
            group by expense.category
            order by sum(expense.amount) desc, expense.category
            """)
    List<CategoryTotal> sumByCategory(
            @Param("userId") String userId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    @Query("""
            select expense.expenseDate as expenseDate, expense.category as category, expense.amount as amount,
                   expense.paymentMethod as paymentMethod
            from ExpenseJpaEntity expense
            where expense.userId = :userId
              and expense.deletedAt is null
              and expense.expenseDate between :startDate and :endDate
              and (:category is null or expense.category = :category)
            order by expense.expenseDate desc, expense.createdAt desc, expense.id
            """)
    Slice<ReportEntry> findReport(
            @Param("userId") String userId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("category") String category,
            Pageable pageable
    );

    interface ReportEntry {
        LocalDate getExpenseDate();

        String getCategory();

        BigDecimal getAmount();

        PaymentMethod getPaymentMethod();
    }
}
