package com.financeiro.whatsapp.client;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ExpenseManagementGateway {
    List<Choice> choices(String userId, LocalDate date, int page);
    Optional<Draft> begin(String userId, UUID expenseId, long revision, Operation operation);
    Optional<Draft> currentEdit(String userId);
    boolean confirm(String userId, UUID draftId, Operation operation, BigDecimal amount);
    boolean cancel(String userId, UUID draftId);

    enum Operation { EDIT, DELETE }

    record Choice(UUID id, long revision, LocalDate expenseDate, String category,
                  BigDecimal amount, String paymentMethod) {}

    record Draft(UUID id, Operation operation, Choice expense) {}
}
