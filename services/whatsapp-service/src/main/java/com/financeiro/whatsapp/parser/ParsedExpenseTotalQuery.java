package com.financeiro.whatsapp.parser;

import java.time.LocalDate;

public record ParsedExpenseTotalQuery(
        String category,
        LocalDate startDate,
        LocalDate endDate
) implements ParsedMessage {

    @Override
    public MessageIntent intent() {
        return MessageIntent.QUERY_EXPENSE_TOTAL;
    }
}
