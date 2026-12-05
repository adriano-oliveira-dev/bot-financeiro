package com.financeiro.expense.expense.application;

import com.financeiro.expense.expense.domain.Expense;

public record CreateExpenseResult(Expense expense, boolean created) {
}
