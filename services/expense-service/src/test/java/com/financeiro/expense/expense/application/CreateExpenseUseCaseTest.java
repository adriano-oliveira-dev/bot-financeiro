package com.financeiro.expense.expense.application;

import com.financeiro.expense.expense.domain.Expense;
import com.financeiro.expense.expense.domain.ExpenseRepository;
import com.financeiro.expense.expense.domain.PaymentMethod;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CreateExpenseUseCaseTest {

    private static final Instant NOW = Instant.parse("2026-09-19T12:00:00Z");

    @Mock
    private ExpenseRepository expenseRepository;

    private CreateExpenseUseCase useCase;

    @BeforeEach
    void setUp() {
        Clock fixedClock = Clock.fixed(NOW, ZoneOffset.UTC);
        useCase = new CreateExpenseUseCase(expenseRepository, fixedClock);
    }

    @Test
    void shouldCreateExpenseWhenMessageIsNew() {
        CreateExpenseCommand command = command("message-001");
        when(expenseRepository.findByWhatsappMessageId("message-001"))
                .thenReturn(Optional.empty());
        when(expenseRepository.save(any(Expense.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        CreateExpenseResult result = useCase.execute(command);

        assertThat(result.created()).isTrue();
        assertThat(result.expense().createdAt()).isEqualTo(NOW);
        assertThat(result.expense().category()).isEqualTo("FEIRA");
        verify(expenseRepository).save(any(Expense.class));
    }

    @Test
    void shouldRejectNewExpenseDatedAfterToday() {
        CreateExpenseCommand future = new CreateExpenseCommand(
                "5511999999999", new BigDecimal("25.00"), "FEIRA", null,
                LocalDate.of(2026, 9, 20), PaymentMethod.PIX, "future-message"
        );

        assertThatThrownBy(() -> useCase.execute(future))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("futuro");
        verify(expenseRepository, never()).save(any());
    }

    @Test
    void shouldReturnExistingExpenseWhenMessageWasAlreadyProcessed() {
        Expense existingExpense = expense("message-001");
        when(expenseRepository.findByWhatsappMessageId("message-001"))
                .thenReturn(Optional.of(existingExpense));

        CreateExpenseResult result = useCase.execute(command("message-001"));

        assertThat(result.created()).isFalse();
        assertThat(result.expense()).isEqualTo(existingExpense);
        verify(expenseRepository, never()).save(any());
    }

    private CreateExpenseCommand command(String messageId) {
        return new CreateExpenseCommand(
                "5511999999999",
                new BigDecimal("49.90"),
                "feira",
                "Compras da semana",
                LocalDate.of(2026, 9, 19),
                PaymentMethod.PIX,
                messageId
        );
    }

    private Expense expense(String messageId) {
        return Expense.create(
                "5511999999999",
                new BigDecimal("49.90"),
                "FEIRA",
                "Compras da semana",
                LocalDate.of(2026, 9, 19),
                PaymentMethod.PIX,
                messageId,
                NOW
        );
    }
}
