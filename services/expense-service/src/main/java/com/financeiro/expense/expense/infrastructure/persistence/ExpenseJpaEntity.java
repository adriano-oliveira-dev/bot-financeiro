package com.financeiro.expense.expense.infrastructure.persistence;

import com.financeiro.expense.expense.domain.Expense;
import com.financeiro.expense.expense.domain.PaymentMethod;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "expenses")
public class ExpenseJpaEntity {

    @Id
    private UUID id;

    @Column(name = "user_id", nullable = false, length = 64)
    private String userId;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 100)
    private String category;

    @Column(length = 500)
    private String description;

    @Column(name = "expense_date", nullable = false)
    private LocalDate expenseDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 30)
    private PaymentMethod paymentMethod;

    @Column(name = "whatsapp_message_id", nullable = false, unique = true, length = 255)
    private String whatsappMessageId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "deleted_at", insertable = false, updatable = false)
    private Instant deletedAt;

    protected ExpenseJpaEntity() {
    }

    private ExpenseJpaEntity(Expense expense) {
        this.id = expense.id();
        this.userId = expense.userId();
        this.amount = expense.amount();
        this.category = expense.category();
        this.description = expense.description();
        this.expenseDate = expense.expenseDate();
        this.paymentMethod = expense.paymentMethod();
        this.whatsappMessageId = expense.whatsappMessageId();
        this.createdAt = expense.createdAt();
    }

    public static ExpenseJpaEntity fromDomain(Expense expense) {
        return new ExpenseJpaEntity(expense);
    }

    public Expense toDomain() {
        return new Expense(
                id,
                userId,
                amount,
                category,
                description,
                expenseDate,
                paymentMethod,
                whatsappMessageId,
                createdAt
        );
    }
}
