package com.financeiro.whatsapp.client;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class ExpenseServiceClientTest {

    private MockRestServiceServer server;
    private ExpenseServiceClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder()
                .baseUrl("http://expense-service.test");
        server = MockRestServiceServer.bindTo(builder).build();
        client = new ExpenseServiceClient(builder.build());
    }

    @Test
    void shouldCreateExpenseOverHttp() {
        server.expect(once(), requestTo("http://expense-service.test/expenses"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        {
                          "userId": "5511999999999",
                          "amount": 49.90,
                          "category": "FEIRA",
                          "description": null,
                          "expenseDate": "2026-09-19",
                          "paymentMethod": "OTHER",
                          "whatsappMessageId": "wamid-001"
                        }
                        """))
                .andRespond(withSuccess("""
                        {
                          "id": "b53fca4a-72ad-4b3f-a3c2-ef44e05ea61e",
                          "userId": "5511999999999",
                          "amount": 49.90,
                          "category": "FEIRA",
                          "description": null,
                          "expenseDate": "2026-09-19",
                          "paymentMethod": "OTHER",
                          "whatsappMessageId": "wamid-001",
                          "createdAt": "2026-09-19T15:00:00Z"
                        }
                        """, MediaType.APPLICATION_JSON));

        ExpenseResponse response = client.createExpense(new CreateExpenseRequest(
                "5511999999999",
                new BigDecimal("49.90"),
                "FEIRA",
                null,
                LocalDate.of(2026, 9, 19),
                "OTHER",
                "wamid-001"
        ));

        assertThat(response.amount()).isEqualByComparingTo("49.90");
        assertThat(response.category()).isEqualTo("FEIRA");
        server.verify();
    }

    @Test
    void shouldQueryCategoryTotalsOverHttp() {
        server.expect(once(), requestTo(
                        "http://expense-service.test/expenses/totals-by-category"
                                + "?userId=5511999999999&startDate=2026-09-01&endDate=2026-09-30"
                ))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        [{"category":"FEIRA","total":33.00},{"category":"TRANSPORTE","total":12.00}]
                        """, MediaType.APPLICATION_JSON));

        assertThat(client.getCategoryTotals(
                "5511999999999", LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30)
        )).containsExactly(
                new CategoryTotal("FEIRA", new BigDecimal("33.00")),
                new CategoryTotal("TRANSPORTE", new BigDecimal("12.00"))
        );
        server.verify();
    }

    @Test
    void shouldQueryTotalWithCategoryOverHttp() {
        server.expect(once(), requestTo(
                        "http://expense-service.test/expenses/total"
                                + "?userId=5511999999999"
                                + "&startDate=2026-09-01"
                                + "&endDate=2026-09-30"
                                + "&category=FEIRA"
                ))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {
                          "userId": "5511999999999",
                          "startDate": "2026-09-01",
                          "endDate": "2026-09-30",
                          "category": "FEIRA",
                          "total": 149.80
                        }
                        """, MediaType.APPLICATION_JSON));

        ExpenseTotalResponse response = client.getTotal(
                "5511999999999",
                LocalDate.of(2026, 9, 1),
                LocalDate.of(2026, 9, 30),
                "FEIRA"
        );

        assertThat(response.total()).isEqualByComparingTo("149.80");
        server.verify();
    }
}
