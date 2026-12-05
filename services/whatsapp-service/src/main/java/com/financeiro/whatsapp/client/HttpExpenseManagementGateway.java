package com.financeiro.whatsapp.client;

import com.financeiro.whatsapp.exception.ExpenseServiceClientException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

@Component
public class HttpExpenseManagementGateway implements ExpenseManagementGateway {
    private static final String ROOT = "/expenses/management";
    private final RestClient client;

    public HttpExpenseManagementGateway(@Qualifier("expenseRestClient") RestClient client) {
        this.client = client;
    }

    @Override
    public List<Choice> choices(String userId, LocalDate date, int page) {
        var choices = request(() -> client.get().uri(uri -> {
            uri.path(ROOT + "/choices").queryParam("userId", userId).queryParam("page", page);
            if (date != null) {
                uri.queryParam("date", date);
            }
            return uri.build();
        }).retrieve().body(new ParameterizedTypeReference<List<Choice>>() {}));
        return choices == null ? List.of() : choices;
    }

    @Override
    public Optional<Draft> begin(String userId, UUID expenseId, long revision, Operation operation) {
        return Optional.ofNullable(request(() -> client.post()
                .uri(ROOT + "/drafts?userId={userId}", userId)
                .body(new Selection(expenseId, revision, operation)).retrieve().body(Draft.class)));
    }

    @Override
    public Optional<Draft> currentEdit(String userId) {
        return Optional.ofNullable(request(() -> client.get()
                .uri(ROOT + "/drafts?userId={userId}", userId).retrieve().body(Draft.class)));
    }

    @Override
    public boolean confirm(String userId, UUID draftId, Operation operation, BigDecimal amount) {
        String endpoint = ROOT + "/drafts/{id}/expense?userId={userId}";
        return Boolean.TRUE.equals(request(() -> operation == Operation.EDIT
                ? client.patch().uri(endpoint, draftId, userId).body(new Correction(amount)).retrieve().body(Boolean.class)
                : client.delete().uri(endpoint, draftId, userId).retrieve().body(Boolean.class)));
    }

    @Override
    public boolean cancel(String userId, UUID draftId) {
        return Boolean.TRUE.equals(request(() -> client.delete()
                .uri(ROOT + "/drafts/{id}?userId={userId}", draftId, userId).retrieve().body(Boolean.class)));
    }

    private <T> T request(Supplier<T> action) {
        try {
            return action.get();
        } catch (RestClientException exception) {
            throw new ExpenseServiceClientException("Não foi possível processar a alteração no expense-service.", exception);
        }
    }

    private record Selection(UUID id, long revision, Operation operation) {}
    private record Correction(BigDecimal amount) {}
}
