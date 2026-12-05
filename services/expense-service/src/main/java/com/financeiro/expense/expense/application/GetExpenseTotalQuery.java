package com.financeiro.expense.expense.application;

import java.time.LocalDate;
import java.util.Locale;
import java.util.Objects;

public record GetExpenseTotalQuery(
        String userId,
        LocalDate startDate,
        LocalDate endDate,
        String category
) {

    public GetExpenseTotalQuery {
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("userId is required");
        }
        userId = userId.trim();
        startDate = Objects.requireNonNull(startDate, "startDate is required");
        endDate = Objects.requireNonNull(endDate, "endDate is required");
        if (endDate.isBefore(startDate)) {
            throw new IllegalArgumentException("endDate must not be before startDate");
        }
        category = normalizeCategory(category);
    }

    private static String normalizeCategory(String category) {
        if (category == null || category.isBlank()) {
            return null;
        }
        return category.trim().toUpperCase(Locale.ROOT);
    }
}
