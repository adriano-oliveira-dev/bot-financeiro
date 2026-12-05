package com.financeiro.whatsapp.client;

import com.financeiro.whatsapp.exception.ExpenseServiceClientException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriBuilder;

import java.time.LocalDate;
import java.util.List;

@Component
public class ExpenseServiceClient implements ExpenseGateway {

    private final RestClient restClient;

    public ExpenseServiceClient(
            @Qualifier("expenseRestClient") RestClient restClient
    ) {
        this.restClient = restClient;
    }

    @Override
    public ExpenseResponse createExpense(CreateExpenseRequest request) {
        try {
            ExpenseResponse response = restClient.post()
                    .uri("/expenses")
                    .body(request)
                    .retrieve()
                    .body(ExpenseResponse.class);
            return requireResponse(response);
        } catch (RestClientException exception) {
            throw new ExpenseServiceClientException(
                    "Nao foi possivel cadastrar o gasto no expense-service.",
                    exception
            );
        }
    }

    @Override
    public ExpenseTotalResponse getTotal(
            String userId,
            LocalDate startDate,
            LocalDate endDate,
            String category
    ) {
        try {
            ExpenseTotalResponse response = restClient.get()
                    .uri(uriBuilder -> buildTotalUri(
                            uriBuilder,
                            userId,
                            startDate,
                            endDate,
                            category
                    ))
                    .retrieve()
                    .body(ExpenseTotalResponse.class);
            return requireResponse(response);
        } catch (RestClientException exception) {
            throw new ExpenseServiceClientException(
                    "Nao foi possivel consultar os gastos no expense-service.",
                    exception
            );
        }
    }

    @Override
    public List<CategoryTotal> getCategoryTotals(String userId, LocalDate startDate, LocalDate endDate) {
        try {
            List<CategoryTotal> response = restClient.get()
                    .uri(uriBuilder -> uriBuilder.path("/expenses/totals-by-category")
                            .queryParam("userId", userId)
                            .queryParam("startDate", startDate)
                            .queryParam("endDate", endDate)
                            .build())
                    .retrieve()
                    .body(new ParameterizedTypeReference<List<CategoryTotal>>() {});
            return requireResponse(response);
        } catch (RestClientException exception) {
            throw new ExpenseServiceClientException(
                    "Nao foi possivel consultar os totais por categoria no expense-service.",
                    exception
            );
        }
    }

    private java.net.URI buildTotalUri(
            UriBuilder uriBuilder,
            String userId,
            LocalDate startDate,
            LocalDate endDate,
            String category
    ) {
        uriBuilder.path("/expenses/total")
                .queryParam("userId", userId)
                .queryParam("startDate", startDate)
                .queryParam("endDate", endDate);
        if (category != null) {
            uriBuilder.queryParam("category", category);
        }
        return uriBuilder.build();
    }

    @Override
    public ExpenseReportPage getReport(String userId, LocalDate startDate, LocalDate endDate, String category, int page) {
        try {
            ExpenseReportPage response = restClient.get()
                    .uri(uriBuilder -> {
                        uriBuilder.path("/expenses/report")
                                .queryParam("userId", userId)
                                .queryParam("startDate", startDate)
                                .queryParam("endDate", endDate)
                                .queryParam("page", page);
                        if (category != null) {
                            uriBuilder.queryParam("category", category);
                        }
                        return uriBuilder.build();
                    })
                    .retrieve()
                    .body(ExpenseReportPage.class);
            return requireResponse(response);
        } catch (RestClientException exception) {
            throw new ExpenseServiceClientException(
                    "Nao foi possivel consultar o relatorio no expense-service.",
                    exception
            );
        }
    }

    private <T> T requireResponse(T response) {
        if (response == null) {
            throw new ExpenseServiceClientException(
                    "O expense-service retornou uma resposta vazia."
            );
        }
        return response;
    }
}
