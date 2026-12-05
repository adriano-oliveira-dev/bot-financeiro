package com.financeiro.whatsapp.parser;

import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class MessageParserService {

    private static final String CATEGORY_AND_PERIOD =
            "(?:\\s+com\\s+(?<category>.+?))?(?:\\s+(?:"
                    + "(?:este|esse|neste|nesse)\\s+m[eê]s|no\\s+m[eê]s\\s+atual"
                    + "|(?<previous>(?:no\\s+)?m[eê]s\\s+passado)"
                    + "|em\\s+(?<month>\\p{L}+\\s+de\\s+\\d{4})))?";
    private static final Pattern TOTAL_QUERY_PATTERN = Pattern.compile(
            "^quanto\\s+gastei(?:\\s+no\\s+total)?" + CATEGORY_AND_PERIOD + "$"
    );
    private static final Pattern REPORT_QUERY_PATTERN = Pattern.compile(
            "^(?:mostre\\s+meus\\s+ga(?:s)?tos|quais\\s+foram\\s+(?:os|meus)\\s+gastos|relat[oó]rio\\s+de\\s+gastos)"
                    + CATEGORY_AND_PERIOD + "(?:\\s*,?\\s+p[aá]gina\\s+(?<page>\\d{1,7}))?$"
    );
    private static final DateTimeFormatter MONTH_INPUT_FORMAT =
            DateTimeFormatter.ofPattern("MMMM 'de' yyyy", Locale.forLanguageTag("pt-BR"));

    private final Clock clock;

    public MessageParserService(Clock clock) {
        this.clock = clock;
    }

    public ParsedMessage parse(String originalMessage) {
        if (originalMessage == null || originalMessage.isBlank()) {
            return new UnrecognizedMessage("A mensagem esta vazia.");
        }

        String message = normalizeMessage(originalMessage);

        Matcher queryMatcher = TOTAL_QUERY_PATTERN.matcher(message);
        if (queryMatcher.matches()) {
            return parseQuery(queryMatcher, false);
        }

        Matcher reportMatcher = REPORT_QUERY_PATTERN.matcher(message);
        if (reportMatcher.matches()) {
            return parseQuery(reportMatcher, true);
        }

        return ExpenseRegistrationParser.parse(message, LocalDate.now(clock));
    }

    private ParsedMessage parseQuery(Matcher matcher, boolean report) {
        YearMonth month = YearMonth.now(clock);
        if (matcher.group("previous") != null) {
            month = month.minusMonths(1);
        } else if (matcher.group("month") != null) {
            try {
                month = YearMonth.parse(matcher.group("month"), MONTH_INPUT_FORMAT);
            } catch (DateTimeParseException exception) {
                return new UnrecognizedMessage(
                        "Informe um mês e um ano, por exemplo: quanto gastei em outubro de 2026?"
                );
            }
        }

        String category = matcher.group("category");
        if (category != null) {
            category = switch (category) {
                case "tudo", "todos os gastos", "todas as categorias" -> null;
                default -> normalizeCategory(category);
            };
        }
        if (report) {
            String pageText = matcher.group("page");
            int page = pageText == null ? 1 : Integer.parseInt(pageText);
            if (page == 0) {
                return new UnrecognizedMessage("Informe uma página a partir de 1.");
            }
            return new ParsedExpenseReportQuery(category, month.atDay(1), month.atEndOfMonth(), page);
        }
        return new ParsedExpenseTotalQuery(category, month.atDay(1), month.atEndOfMonth());
    }

    private String normalizeMessage(String message) {
        return stripTerminalPunctuation(message)
                .trim()
                .replaceAll("\\s+", " ")
                .toLowerCase(Locale.ROOT);
    }

    private String stripTerminalPunctuation(String message) {
        return message.replaceFirst("[.!?]+\\s*$", "");
    }

    private String normalizeCategory(String category) {
        return category.trim().toUpperCase(Locale.ROOT);
    }
}
