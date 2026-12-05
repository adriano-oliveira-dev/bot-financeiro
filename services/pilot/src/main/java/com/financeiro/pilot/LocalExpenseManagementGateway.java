package com.financeiro.pilot;

import com.financeiro.expense.expense.application.ExpenseManagementService;
import com.financeiro.whatsapp.client.ExpenseManagementGateway;
import com.financeiro.whatsapp.exception.ExpenseServiceClientException;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.TransactionException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

@Component
public class LocalExpenseManagementGateway implements ExpenseManagementGateway {
    private final ExpenseManagementService service;

    public LocalExpenseManagementGateway(ExpenseManagementService service) {
        this.service = service;
    }

    @Override
    public List<Choice> choices(String userId, LocalDate date, int page) {
        return request(() -> service.choices(userId, date, page).stream().map(this::choice).toList());
    }

    @Override
    public Optional<Draft> begin(String userId, UUID expenseId, long revision, Operation operation) {
        return request(() -> service.begin(userId, expenseId, revision, backendOperation(operation)).map(this::draft));
    }

    @Override
    public Optional<Draft> currentEdit(String userId) {
        return request(() -> service.currentEdit(userId).map(this::draft));
    }

    @Override
    public boolean confirm(String userId, UUID draftId, Operation operation, BigDecimal amount) {
        return request(() -> service.confirm(userId, draftId, backendOperation(operation), amount));
    }

    @Override
    public boolean cancel(String userId, UUID draftId) {
        return request(() -> service.cancel(userId, draftId));
    }

    private ExpenseManagementService.Operation backendOperation(Operation operation) {
        return ExpenseManagementService.Operation.valueOf(operation.name());
    }

    private Draft draft(ExpenseManagementService.Draft value) {
        return new Draft(value.id(), Operation.valueOf(value.operation().name()), choice(value.expense()));
    }

    private Choice choice(ExpenseManagementService.Choice value) {
        return new Choice(value.id(), value.revision(), value.expenseDate(),
                value.category(), value.amount(), value.paymentMethod());
    }

    private <T> T request(Supplier<T> action) {
        try {
            return action.get();
        } catch (DataAccessException | TransactionException exception) {
            throw new ExpenseServiceClientException("Não foi possível processar a alteração.", exception);
        }
    }
}
