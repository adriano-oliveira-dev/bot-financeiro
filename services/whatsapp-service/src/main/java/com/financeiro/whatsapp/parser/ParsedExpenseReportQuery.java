package com.financeiro.whatsapp.parser;

import java.time.LocalDate;

public record ParsedExpenseReportQuery(String category, LocalDate startDate, LocalDate endDate, int page)
        implements ParsedMessage {

    @Override
    public MessageIntent intent() {
        return MessageIntent.QUERY_EXPENSE_REPORT;
    }
}
