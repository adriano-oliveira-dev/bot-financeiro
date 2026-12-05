package com.financeiro.expense.expense.api;

import com.financeiro.expense.expense.application.CreateExpenseCommand;
import com.financeiro.expense.expense.domain.PaymentMethod;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CreateExpenseRequest(
        @NotBlank @Size(max = 64) String userId,
        @NotNull @DecimalMin(value = "0.01") @Digits(integer = 17, fraction = 2) BigDecimal amount,
        @NotBlank @Size(max = 100) String category,
        @Size(max = 500) String description,
        @NotNull LocalDate expenseDate,
        @NotNull PaymentMethod paymentMethod,
        @NotBlank @Size(max = 255) String whatsappMessageId
) {

    CreateExpenseCommand toCommand() {
        return new CreateExpenseCommand(
                userId,
                amount,
                category,
                description,
                expenseDate,
                paymentMethod,
                whatsappMessageId
        );
    }
}
