package com.financeiro.expense.expense.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ExpenseTest {

    private static final Instant CREATED_AT = Instant.parse("2026-09-19T12:00:00Z");
    private static final LocalDate EXPENSE_DATE = LocalDate.of(2026, 9, 19);

    @Test
    void shouldCreateAndNormalizeExpense() {
        Expense expense = Expense.create(
                " 5511999999999 ",
                new BigDecimal("49.9"),
                " feira ",
                " Compras da semana ",
                EXPENSE_DATE,
                PaymentMethod.PIX,
                " message-001 ",
                CREATED_AT
        );

        assertThat(expense.id()).isNotNull();
        assertThat(expense.userId()).isEqualTo("5511999999999");
        assertThat(expense.amount()).isEqualByComparingTo("49.90");
        assertThat(expense.category()).isEqualTo("FEIRA");
        assertThat(expense.description()).isEqualTo("Compras da semana");
        assertThat(expense.expenseDate()).isEqualTo(EXPENSE_DATE);
        assertThat(expense.paymentMethod()).isEqualTo(PaymentMethod.PIX);
        assertThat(expense.whatsappMessageId()).isEqualTo("message-001");
        assertThat(expense.createdAt()).isEqualTo(CREATED_AT);
    }

    @Test
    void shouldConvertBlankDescriptionToNull() {
        Expense expense = validExpense(new BigDecimal("10.00"), "   ");

        assertThat(expense.description()).isNull();
    }

    @Test
    void shouldRejectZeroAmount() {
        assertThatThrownBy(() -> validExpense(BigDecimal.ZERO, "Taxi"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("amount must be greater than zero");
    }

    @Test
    void shouldRejectNegativeAmount() {
        assertThatThrownBy(() -> validExpense(new BigDecimal("-1.00"), "Taxi"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("amount must be greater than zero");
    }

    @Test
    void shouldRejectAmountWithMoreThanTwoDecimalPlaces() {
        assertThatThrownBy(() -> validExpense(new BigDecimal("10.999"), "Taxi"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("amount must have at most two decimal places");
    }

    @Test
    void shouldRejectBlankCategory() {
        assertThatThrownBy(() -> Expense.create(
                "5511999999999",
                new BigDecimal("10.00"),
                " ",
                "Taxi",
                EXPENSE_DATE,
                PaymentMethod.CASH,
                "message-001",
                CREATED_AT
        )).isInstanceOf(IllegalArgumentException.class)
                .hasMessage("category is required");
    }

    @Test
    void shouldRequirePaymentMethod() {
        assertThatThrownBy(() -> Expense.create(
                "5511999999999",
                new BigDecimal("10.00"),
                "TRANSPORTE",
                "Taxi",
                EXPENSE_DATE,
                null,
                "message-001",
                CREATED_AT
        )).isInstanceOf(NullPointerException.class)
                .hasMessage("paymentMethod is required");
    }

    private Expense validExpense(BigDecimal amount, String description) {
        return Expense.create(
                "5511999999999",
                amount,
                "TRANSPORTE",
                description,
                EXPENSE_DATE,
                PaymentMethod.CASH,
                "message-001",
                CREATED_AT
        );
    }
}
