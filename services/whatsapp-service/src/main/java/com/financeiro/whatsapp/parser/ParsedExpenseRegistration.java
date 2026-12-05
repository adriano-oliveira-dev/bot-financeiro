package com.financeiro.whatsapp.parser;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ParsedExpenseRegistration(
        BigDecimal amount,
        String category,
        LocalDate expenseDate,
        String paymentMethod
) implements ParsedMessage {

    @Override
    public MessageIntent intent() {
        return MessageIntent.REGISTER_EXPENSE;
    }
}
