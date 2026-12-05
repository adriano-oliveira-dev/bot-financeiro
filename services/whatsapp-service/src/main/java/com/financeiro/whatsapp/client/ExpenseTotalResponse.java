package com.financeiro.whatsapp.client;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ExpenseTotalResponse(
        String userId,
        LocalDate startDate,
        LocalDate endDate,
        String category,
        BigDecimal total
) {
}
