package com.financeiro.whatsapp.messaging;

import com.financeiro.whatsapp.client.CategoryTotal;
import com.financeiro.whatsapp.client.CreateExpenseRequest;
import com.financeiro.whatsapp.client.ExpenseResponse;
import com.financeiro.whatsapp.client.ExpenseServiceClient;
import com.financeiro.whatsapp.client.ExpenseTotalResponse;
import com.financeiro.whatsapp.exception.ExpenseServiceClientException;
import com.financeiro.whatsapp.parser.MessageParserService;
import com.financeiro.whatsapp.parser.ParsedExpenseRegistration;
import com.financeiro.whatsapp.parser.ParsedExpenseTotalQuery;
import com.financeiro.whatsapp.parser.UnrecognizedMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.time.ZoneId;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MessageProcessingServiceTest {

    @Mock
    private MessageParserService parser;

    @Mock
    private ExpenseServiceClient expenseServiceClient;

    private final Clock clock = Clock.fixed(
            Instant.parse("2026-09-19T15:00:00Z"),
            ZoneId.of("America/Sao_Paulo")
    );
    private MessageProcessingService service;

    @BeforeEach
    void setUp() {
        service = new MessageProcessingService(parser, expenseServiceClient, clock);
    }

    @Test
    void shouldRegisterExpenseAndFormatConfirmation() {
        when(parser.parse("gastei 49,90 com feira"))
                .thenReturn(new ParsedExpenseRegistration(
                        new BigDecimal("49.90"),
                        "FEIRA",
                        LocalDate.of(2026, 9, 19),
                        "OTHER"
                ));
        when(expenseServiceClient.createExpense(any(CreateExpenseRequest.class)))
                .thenReturn(expenseResponse());

        String reply = service.process(
                "5511999999999",
                "wamid-001",
                "gastei 49,90 com feira"
        );

        assertThat(reply).isEqualTo(
                "Gasto registrado: R$ 49,90 em Feira, no dia 19/09/2026."
        );
        ArgumentCaptor<CreateExpenseRequest> requestCaptor =
                ArgumentCaptor.forClass(CreateExpenseRequest.class);
        verify(expenseServiceClient).createExpense(requestCaptor.capture());
        assertThat(requestCaptor.getValue().paymentMethod()).isEqualTo("OTHER");
        assertThat(requestCaptor.getValue().whatsappMessageId()).isEqualTo("wamid-001");
        assertThat(requestCaptor.getValue().description()).isNull();
    }

    @Test
    void shouldQueryCategoryTotalAndFormatReply() {
        LocalDate startDate = LocalDate.of(2026, 9, 1);
        LocalDate endDate = LocalDate.of(2026, 9, 30);
        when(parser.parse("quanto gastei com feira este mes?"))
                .thenReturn(new ParsedExpenseTotalQuery("FEIRA", startDate, endDate));
        when(expenseServiceClient.getTotal(
                "5511999999999", startDate, endDate, "FEIRA"
        )).thenReturn(new ExpenseTotalResponse(
                "5511999999999",
                startDate,
                endDate,
                "FEIRA",
                new BigDecimal("149.80")
        ));

        String reply = service.process(
                "5511999999999",
                "wamid-002",
                "quanto gastei com feira este mes?"
        );

        assertThat(reply).isEqualTo("Você gastou R$ 149,80 com Feira neste mês.");
    }

    @Test
    void shouldReportGrandTotalAndEachCategoryForHistoricalMonth() {
        MessageProcessingService historicalService =
                new MessageProcessingService(new MessageParserService(clock), expenseServiceClient, clock);
        String userId = "5511999999999";
        when(expenseServiceClient.getCategoryTotals(userId, LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 31)))
                .thenReturn(List.of(
                        new CategoryTotal("FEIRA", new BigDecimal("33.00")),
                        new CategoryTotal("TRANSPORTE", new BigDecimal("12.75"))
                ));

        assertThat(historicalService.process(userId, "wamid-summary", "Quanto gastei no mês passado?"))
                .isEqualTo("""
                        Você gastou R$ 45,75 em agosto de 2026.

                        Por categoria:
                        • Feira: R$ 33,00
                        • Transporte: R$ 12,75""");
        verify(expenseServiceClient, never()).createExpense(any());
    }

    @Test
    void shouldReturnFriendlyReplyWhenNoExpensesExist() {
        LocalDate startDate = LocalDate.of(2026, 9, 1);
        LocalDate endDate = LocalDate.of(2026, 9, 30);
        when(parser.parse("quanto gastei este mes?"))
                .thenReturn(new ParsedExpenseTotalQuery(null, startDate, endDate));
        when(expenseServiceClient.getCategoryTotals("5511999999999", startDate, endDate))
                .thenReturn(List.of());

        String reply = service.process(
                "5511999999999",
                "wamid-003",
                "quanto gastei este mes?"
        );

        assertThat(reply).isEqualTo("Não encontrei gastos neste mês.");
    }

    @Test
    void shouldUseStoredExpensesAndNameHistoricalMonth() {
        MessageProcessingService historicalService =
                new MessageProcessingService(new MessageParserService(clock), expenseServiceClient, clock);
        String userId = "5511999999999";
        LocalDate startDate = LocalDate.of(2026, 8, 1);
        LocalDate endDate = LocalDate.of(2026, 8, 31);
        when(expenseServiceClient.getTotal(userId, startDate, endDate, "FEIRA"))
                .thenReturn(new ExpenseTotalResponse(
                        userId, startDate, endDate, "FEIRA", new BigDecimal("33.00")
                ));

        String reply = historicalService.process(userId, "wamid-006",
                "Quanto gastei com feira no mês passado?");

        assertThat(reply).isEqualTo("Você gastou R$ 33,00 com Feira em agosto de 2026.");
        verify(expenseServiceClient, never()).createExpense(any());
    }

    @Test
    void shouldReturnParserGuidanceWithoutCallingExpenseService() {
        when(parser.parse("mensagem desconhecida"))
                .thenReturn(new UnrecognizedMessage("Use: gastei 49,90 com feira."));

        String reply = service.process(
                "5511999999999",
                "wamid-004",
                "mensagem desconhecida"
        );

        assertThat(reply).isEqualTo("Use: gastei 49,90 com feira.");
        verify(expenseServiceClient, never()).createExpense(any());
    }

    @Test
    void shouldReturnTemporaryFailureReplyWhenExpenseServiceIsUnavailable() {
        when(parser.parse("gastei 49,90 com feira"))
                .thenReturn(new ParsedExpenseRegistration(
                        new BigDecimal("49.90"),
                        "FEIRA",
                        LocalDate.of(2026, 9, 19),
                        "OTHER"
                ));
        when(expenseServiceClient.createExpense(any(CreateExpenseRequest.class)))
                .thenThrow(new ExpenseServiceClientException("unavailable"));

        String reply = service.process(
                "5511999999999",
                "wamid-005",
                "gastei 49,90 com feira"
        );

        assertThat(reply).isEqualTo(
                "Não consegui acessar seus gastos agora. Tente novamente em instantes."
        );
    }

    private ExpenseResponse expenseResponse() {
        return new ExpenseResponse(
                UUID.fromString("b53fca4a-72ad-4b3f-a3c2-ef44e05ea61e"),
                "5511999999999",
                new BigDecimal("49.90"),
                "FEIRA",
                null,
                LocalDate.of(2026, 9, 19),
                "OTHER",
                "wamid-001",
                Instant.parse("2026-09-19T15:00:00Z")
        );
    }
}
