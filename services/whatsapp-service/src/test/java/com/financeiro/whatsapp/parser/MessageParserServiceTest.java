package com.financeiro.whatsapp.parser;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;

class MessageParserServiceTest {

    private MessageParserService parser;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(
                Instant.parse("2026-09-19T15:00:00Z"),
                ZoneId.of("America/Sao_Paulo")
        );
        parser = new MessageParserService(clock);
    }

    @Test
    void shouldParseExpenseWithIntegerAmount() {
        ParsedMessage result = parser.parse("Gastei 100 com feira.");

        assertThat(result)
                .isInstanceOfSatisfying(ParsedExpenseRegistration.class, expense -> {
                    assertThat(expense.intent()).isEqualTo(MessageIntent.REGISTER_EXPENSE);
                    assertThat(expense.amount()).isEqualByComparingTo("100.00");
                    assertThat(expense.category()).isEqualTo("FEIRA");
                    assertThat(expense.expenseDate()).isEqualTo(LocalDate.of(2026, 9, 19));
                });
    }

    @Test
    void shouldParseDecimalAmountAndOptionalCurrencyWord() {
        ParsedMessage result = parser.parse("gastei 49,90 reais com roupa");

        assertThat(result)
                .isInstanceOfSatisfying(ParsedExpenseRegistration.class, expense -> {
                    assertThat(expense.amount()).isEqualByComparingTo("49.90");
                    assertThat(expense.category()).isEqualTo("ROUPA");
                });
    }

    @Test
    void shouldUsePreviousDayWhenMessageEndsWithOntem() {
        ParsedMessage result = parser.parse("gastei 30 com transporte ontem");

        assertThat(result)
                .isInstanceOfSatisfying(ParsedExpenseRegistration.class, expense -> {
                    assertThat(expense.category()).isEqualTo("TRANSPORTE");
                    assertThat(expense.expenseDate()).isEqualTo(LocalDate.of(2026, 9, 18));
                });
    }

    @ParameterizedTest
    @CsvSource({
            "Gastei 25 com transporte no Pix ontem, TRANSPORTE, PIX, 2026-09-18",
            "Gastei 25 com feira ontem em dinheiro, FEIRA, CASH, 2026-09-18",
            "Paguei 25 no mercado no cartão de crédito, MERCADO, CREDIT_CARD, 2026-09-19",
            "Gastei 25 com feira no debito hoje, FEIRA, DEBIT_CARD, 2026-09-19",
            "Gastei 25 com feira, FEIRA, OTHER, 2026-09-19"
    })
    void shouldSeparatePaymentMethodFromCategoryAndDate(
            String message, String category, String paymentMethod, LocalDate date
    ) {
        assertThat(parser.parse(message))
                .isEqualTo(new ParsedExpenseRegistration(new java.math.BigDecimal("25.00"), category, date, paymentMethod));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Pix Gastei 168,90 em livros",
            "Pix | Gastei 168,90 com livros",
            "| Pix | Gastei 168,90 com livros",
            "Gastei no Pix 168,90 com livros",
            "Gastei 168,90 Pix com livros",
            "Livros | gastei R$ 168,90 | via Pix"
    })
    void shouldRegisterRegardlessOfComponentOrder(String message) {
        assertThat(parser.parse(message)).isEqualTo(new ParsedExpenseRegistration(
                new java.math.BigDecimal("168.90"), "LIVROS", LocalDate.of(2026, 9, 19), "PIX"
        ));
    }

    @Test
    void shouldReadExplicitDateAndPaymentWithoutChangingCategory() {
        assertThat(parser.parse("Gastei 25.00 com corte de cabelo no Pix, no dia 17/09/2026"))
                .isEqualTo(new ParsedExpenseRegistration(
                        new java.math.BigDecimal("25.00"), "CORTE DE CABELO", LocalDate.of(2026, 9, 17), "PIX"
                ));
    }

    @Test
    void shouldRejectImpossibleDateInsteadOfRecordingToday() {
        assertThat(parser.parse("Gastei 25.00 com corte de cabelo no Pix, no dia 31/11/2026"))
                .isInstanceOfSatisfying(UnrecognizedMessage.class,
                        message -> assertThat(message.reason()).contains("data é inválida"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Gastei 25 com cabelo em 20/09/2026",
            "Amanhã gastei 25 com cabelo",
            "Gastei 25 com feira na próxima segunda"
    })
    void shouldRejectFutureExpenses(String message) {
        assertThat(parser.parse(message)).isInstanceOfSatisfying(UnrecognizedMessage.class,
                reply -> assertThat(reply.reason()).contains("gastos já realizados"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"Relatório de gastos", "Quais foram os gastos esse mês?", "Mostre meus gatos esse mês!"})
    void shouldRecognizeNaturalReportRequests(String message) {
        assertThat(parser.parse(message)).isEqualTo(new ParsedExpenseReportQuery(
                null, LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30), 1
        ));
    }

    @Test
    void shouldTreatEverythingAsGeneralSummary() {
        assertThat(parser.parse("Quanto gastei com tudo esse mês?"))
                .isEqualTo(new ParsedExpenseTotalQuery(null, LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30)));
    }

    @Test
    void shouldParsePaidAtCategoryPhrase() {
        ParsedMessage result = parser.parse("Paguei 49,90 no mercado ontem.");

        assertThat(result)
                .isInstanceOfSatisfying(ParsedExpenseRegistration.class, expense -> {
                    assertThat(expense.amount()).isEqualByComparingTo("49.90");
                    assertThat(expense.category()).isEqualTo("MERCADO");
                    assertThat(expense.expenseDate()).isEqualTo(LocalDate.of(2026, 9, 18));
                });
    }

    @ParameterizedTest
    @ValueSource(strings = {"Quanto gastei com feira este mês?", "Quanto gastei com feira esse mês ?", "Quanto gastei com feira nesse mês?"})
    void shouldParseCurrentMonthTotalByCategory(String message) {
        ParsedMessage result = parser.parse(message);

        assertThat(result)
                .isInstanceOfSatisfying(ParsedExpenseTotalQuery.class, query -> {
                    assertThat(query.intent()).isEqualTo(MessageIntent.QUERY_EXPENSE_TOTAL);
                    assertThat(query.category()).isEqualTo("FEIRA");
                    assertThat(query.startDate()).isEqualTo(LocalDate.of(2026, 9, 1));
                    assertThat(query.endDate()).isEqualTo(LocalDate.of(2026, 9, 30));
                });
    }

    @Test
    void shouldParseCurrentMonthGeneralTotal() {
        ParsedMessage result = parser.parse("quanto gastei no total este mes?");

        assertThat(result)
                .isInstanceOfSatisfying(ParsedExpenseTotalQuery.class, query -> {
                    assertThat(query.category()).isNull();
                    assertThat(query.startDate()).isEqualTo(LocalDate.of(2026, 9, 1));
                    assertThat(query.endDate()).isEqualTo(LocalDate.of(2026, 9, 30));
                });
    }

    @Test
    void shouldParsePreviousMonthAcrossYearBoundary() {
        Clock january = Clock.fixed(
                Instant.parse("2027-01-01T15:00:00Z"),
                ZoneId.of("America/Sao_Paulo")
        );
        ParsedMessage result = new MessageParserService(january)
                .parse("Quanto gastei no mês passado?");

        assertThat(result)
                .isEqualTo(new ParsedExpenseTotalQuery(
                        null,
                        LocalDate.of(2026, 12, 1),
                        LocalDate.of(2026, 12, 31)
                ));
    }

    @Test
    void shouldParseExplicitMonthWithCategoryAndLeapYear() {
        ParsedMessage result = parser.parse("Quanto gastei com transporte em fevereiro de 2024?");

        assertThat(result)
                .isEqualTo(new ParsedExpenseTotalQuery(
                        "TRANSPORTE",
                        LocalDate.of(2024, 2, 1),
                        LocalDate.of(2024, 2, 29)
                ));
    }

    @Test
    void shouldParseReportWithOptionalCategoryAndPage() {
        assertThat(parser.parse("Mostre meus gastos com transporte em outubro de 2025 página 2?"))
                .isEqualTo(new ParsedExpenseReportQuery(
                        "TRANSPORTE", LocalDate.of(2025, 10, 1), LocalDate.of(2025, 10, 31), 2
                ));
        assertThat(parser.parse("Relatório de gastos no mês passado"))
                .isEqualTo(new ParsedExpenseReportQuery(
                        null, LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 31), 1
                ));
    }

    @Test
    void shouldExplainHowToSpecifyInvalidMonth() {
        ParsedMessage result = parser.parse("Quanto gastei em setembroo de 2025?");

        assertThat(result)
                .isInstanceOfSatisfying(UnrecognizedMessage.class,
                        unknown -> assertThat(unknown.reason()).contains("Informe um mês e um ano"));
    }

    @Test
    void shouldReturnHelpfulResultForUnknownMessage() {
        ParsedMessage result = parser.parse("Quero ver meus gastos");

        assertThat(result)
                .isInstanceOfSatisfying(UnrecognizedMessage.class, unknown -> {
                    assertThat(unknown.intent()).isEqualTo(MessageIntent.UNKNOWN);
                    assertThat(unknown.reason()).contains("gastei 49,90 com feira");
                });
    }

    @Test
    void shouldReturnUnrecognizedResultForBlankMessage() {
        ParsedMessage result = parser.parse("   ");

        assertThat(result)
                .isInstanceOfSatisfying(
                        UnrecognizedMessage.class,
                        unknown -> assertThat(unknown.reason()).contains("vazia")
                );
    }

    @Test
    void shouldRejectZeroAmount() {
        ParsedMessage result = parser.parse("gastei 0 com feira");

        assertThat(result)
                .isInstanceOfSatisfying(
                        UnrecognizedMessage.class,
                        unknown -> assertThat(unknown.reason()).contains("maior que zero")
                );
    }
}
