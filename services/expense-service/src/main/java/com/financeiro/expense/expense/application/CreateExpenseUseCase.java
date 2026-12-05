package com.financeiro.expense.expense.application;

import com.financeiro.expense.expense.domain.Expense;
import com.financeiro.expense.expense.domain.ExpenseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;

@Service
public class CreateExpenseUseCase {

    private final ExpenseRepository expenseRepository;
    private final Clock clock;

    public CreateExpenseUseCase(ExpenseRepository expenseRepository, Clock clock) {
        this.expenseRepository = expenseRepository;
        this.clock = clock;
    }

    @Transactional
    public CreateExpenseResult execute(CreateExpenseCommand command) {
        return expenseRepository.findByWhatsappMessageId(command.whatsappMessageId())
                .map(expense -> new CreateExpenseResult(expense, false))
                .orElseGet(() -> createExpense(command));
    }

    private CreateExpenseResult createExpense(CreateExpenseCommand command) {
        Instant receivedAt = clock.instant();
        if (command.expenseDate().isAfter(LocalDate.ofInstant(receivedAt, clock.getZone()))) {
            throw new IllegalArgumentException("A data do gasto não pode estar no futuro.");
        }
        Expense expense = Expense.create(
                command.userId(),
                command.amount(),
                command.category(),
                command.description(),
                command.expenseDate(),
                command.paymentMethod(),
                command.whatsappMessageId(),
                receivedAt
        );
        return new CreateExpenseResult(expenseRepository.save(expense), true);
    }
}
