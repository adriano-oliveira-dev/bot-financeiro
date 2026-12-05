package com.financeiro.whatsapp.messaging;

import com.financeiro.whatsapp.client.CategoryTotal;
import com.financeiro.whatsapp.client.CreateExpenseRequest;
import com.financeiro.whatsapp.client.ExpenseGateway;
import com.financeiro.whatsapp.client.ExpenseReportPage;
import com.financeiro.whatsapp.client.ExpenseResponse;
import com.financeiro.whatsapp.client.ExpenseTotalResponse;
import com.financeiro.whatsapp.exception.ExpenseServiceClientException;
import com.financeiro.whatsapp.parser.MessageParserService;
import com.financeiro.whatsapp.parser.ParsedExpenseRegistration;
import com.financeiro.whatsapp.parser.ParsedExpenseReportQuery;
import com.financeiro.whatsapp.parser.ParsedExpenseTotalQuery;
import com.financeiro.whatsapp.parser.ParsedMessage;
import com.financeiro.whatsapp.parser.UnrecognizedMessage;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

@Service
public class MessageProcessingService {

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private static final DateTimeFormatter MONTH_FORMAT =
            DateTimeFormatter.ofPattern("MMMM 'de' uuuu", Locale.forLanguageTag("pt-BR"));

    private final MessageParserService parser;
    private final ExpenseGateway expenseServiceClient;
    private final Clock clock;

    public MessageProcessingService(
            MessageParserService parser,
            ExpenseGateway expenseServiceClient,
            Clock clock
    ) {
        this.parser = parser;
        this.expenseServiceClient = expenseServiceClient;
        this.clock = clock;
    }

    public String process(
            String userId,
            String whatsappMessageId,
            String messageText
    ) {
        requireText(userId, "userId");
        requireText(whatsappMessageId, "whatsappMessageId");

        ParsedMessage parsedMessage = parser.parse(messageText);
        try {
            return switch (parsedMessage) {
                case ParsedExpenseRegistration registration -> registerExpense(
                        userId,
                        whatsappMessageId,
                        registration
                );
                case ParsedExpenseTotalQuery query -> getExpenseTotal(userId, query);
                case ParsedExpenseReportQuery query -> getExpenseReport(userId, query);
                case UnrecognizedMessage unknown -> unknown.reason();
            };
        } catch (ExpenseServiceClientException exception) {
            return "Não consegui acessar seus gastos agora. Tente novamente em instantes.";
        }
    }

    private String registerExpense(
            String userId,
            String whatsappMessageId,
            ParsedExpenseRegistration registration
    ) {
        ExpenseResponse expense = expenseServiceClient.createExpense(
                new CreateExpenseRequest(
                        userId.trim(),
                        registration.amount(),
                        registration.category(),
                        null,
                        registration.expenseDate(),
                        registration.paymentMethod(),
                        whatsappMessageId.trim()
                )
        );

        String method = "OTHER".equals(expense.paymentMethod()) || expense.paymentMethod() == null
                ? "" : " · " + formatPaymentMethod(expense.paymentMethod());
        return "Gasto registrado: "
                + formatMoney(expense.amount())
                + " em "
                + formatCategory(expense.category())
                + ", no dia "
                + DATE_FORMAT.format(expense.expenseDate())
                + method + ".";
    }

    private String getExpenseTotal(
            String userId,
            ParsedExpenseTotalQuery query
    ) {
        YearMonth month = YearMonth.from(query.startDate());
        String period = month.equals(YearMonth.now(clock))
                ? "neste mês"
                : "em " + MONTH_FORMAT.format(month);

        if (query.category() == null) {
            return summarizeExpenses(userId, query, period);
        }

        ExpenseTotalResponse response = expenseServiceClient.getTotal(
                userId.trim(), query.startDate(), query.endDate(), query.category()
        );
        String category = " com " + formatCategory(query.category());
        if (response.total().signum() == 0) {
            return "Não encontrei gastos" + category + " " + period + ".";
        }

        return "Você gastou " + formatMoney(response.total()) + category + " " + period + ".";
    }

    private String summarizeExpenses(String userId, ParsedExpenseTotalQuery query, String period) {
        List<CategoryTotal> categories = expenseServiceClient.getCategoryTotals(
                userId.trim(), query.startDate(), query.endDate()
        );
        if (categories.isEmpty()) {
            return "Não encontrei gastos " + period + ".";
        }

        BigDecimal total = categories.stream()
                .map(CategoryTotal::total)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        StringBuilder reply = new StringBuilder(
                "Você gastou " + formatMoney(total) + " " + period + ".\n\nPor categoria:"
        );
        for (CategoryTotal category : categories) {
            reply.append("\n• ").append(formatCategory(category.category()))
                    .append(": ").append(formatMoney(category.total()));
        }
        return reply.toString();
    }

    private String getExpenseReport(String userId, ParsedExpenseReportQuery query) {
        ExpenseReportPage report = expenseServiceClient.getReport(
                userId.trim(), query.startDate(), query.endDate(), query.category(), query.page()
        );
        String category = query.category() == null ? "" : " com " + formatCategory(query.category());
        String period = " em " + MONTH_FORMAT.format(YearMonth.from(query.startDate()));
        if (report.entries().isEmpty()) {
            return query.page() == 1
                    ? "Não encontrei gastos" + category + period + "."
                    : "Não encontrei lançamentos na página " + query.page() + ".";
        }

        StringBuilder reply = new StringBuilder("Gastos" + category + period
                + " (página " + query.page() + ")");
        for (ExpenseReportPage.Entry entry : report.entries()) {
            reply.append("\n• ").append(DATE_FORMAT.format(entry.expenseDate()))
                    .append(" · ").append(formatCategory(entry.category()))
                    .append(" · ").append(formatMoney(entry.amount()))
                    .append(" · ").append(formatPaymentMethod(entry.paymentMethod()));
        }
        if (report.hasNext()) {
            reply.append("\n\nPara continuar, envie:\nMostre meus gastos")
                    .append(category).append(period).append(" página ").append(query.page() + 1);
        }
        return reply.toString();
    }

    private String formatPaymentMethod(String paymentMethod) {
        return switch (paymentMethod) {
            case "PIX" -> "Pix";
            case "CASH" -> "Dinheiro";
            case "CREDIT_CARD" -> "Cartão de crédito";
            case "DEBIT_CARD" -> "Cartão de débito";
            case null, default -> "não informado";
        };
    }

    private String formatMoney(BigDecimal amount) {
        return "R$ " + amount.setScale(2).toPlainString().replace('.', ',');
    }

    private String formatCategory(String category) {
        String normalized = category.toLowerCase(Locale.ROOT);
        return normalized.substring(0, 1).toUpperCase(Locale.ROOT)
                + normalized.substring(1);
    }

    private void requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " is required");
        }
    }
}
