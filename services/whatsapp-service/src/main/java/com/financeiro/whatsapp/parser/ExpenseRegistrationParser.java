package com.financeiro.whatsapp.parser;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Locale;
import java.util.regex.Pattern;

final class ExpenseRegistrationParser {

    private static final Pattern VERB = Pattern.compile("(?<![\\p{L}\\d])(?:gastei|paguei)(?![\\p{L}\\d])");
    private static final Pattern NEGATED_VERB = Pattern.compile(
            "\\b(?:n[aã]o|nunca|se|ser[aá] que) (?:eu )?(?:gastei|paguei)\\b"
    );
    private static final Pattern DATE = Pattern.compile(
            "(?<![\\p{L}\\d/])(?:(?:no dia|dia|em)\\s+)?"
                    + "(\\d{1,4}/\\d{1,4}(?:/\\d{1,4})?|hoje|anteontem|ontem|amanh[ãa])(?![\\p{L}\\d/])"
    );
    private static final Pattern FUTURE = Pattern.compile(
            "\\b(?:daqui a|(?:dia|semana|m[eê]s|ano) que vem|"
                    + "pr[oó]xim[oa] (?:dia|semana|m[eê]s|ano|domingo|segunda|ter[cç]a|quarta|quinta|sexta|s[aá]bado))\\b"
    );
    private static final Pattern DATE_HINT = Pattern.compile("\\bno dia\\b|\\d\\s*/\\s*\\d");
    private static final String METHOD = "(pix|dinheiro|(?:cart[aã]o\\s+de\\s+)?(?:cr[eé]dito|d[eé]bito))";
    private static final Pattern PAYMENT = Pattern.compile(
            "(?<![\\p{L}\\d])(?:(no|na|em|via|por|com)\\s+)?" + METHOD + "(?![\\p{L}\\d])"
    );
    private static final Pattern AMOUNT = Pattern.compile(
            "(?<![\\p{L}\\d.,/])(-\\s*)?(?:r\\$\\s*)?(-?\\s?\\d+(?:[.,]\\d{1,2})?)"
                    + "(?:\\s*reais?)?(?=$|[\\s;|]|,(?!\\d))"
    );
    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("d/M/uuuu").withResolverStyle(ResolverStyle.STRICT);
    private static final String GUIDE = "Use, por exemplo: gastei 49,90 com feira. "
            + "Para consultar, envie: quanto gastei este mês?";

    private ExpenseRegistrationParser() {}

    static ParsedMessage parse(String message, LocalDate today) {
        var verb = VERB.matcher(message);
        if (!verb.find() || NEGATED_VERB.matcher(message).find()) {
            return new UnrecognizedMessage(GUIDE);
        }
        String details = remove(message, verb.start(), verb.end());
        if (VERB.matcher(details).find()) {
            return new UnrecognizedMessage("Envie um gasto por mensagem.");
        }
        if (FUTURE.matcher(details).find()) {
            return futureExpense();
        }

        LocalDate date = today;
        var dates = DATE.matcher(details);
        if (dates.find()) {
            String dateText = dates.group(1);
            int start = dates.start();
            int end = dates.end();
            if (dates.find()) {
                return new UnrecognizedMessage("Encontrei mais de uma data. Informe só a data do gasto.");
            }
            try {
                date = switch (dateText) {
                    case "hoje" -> today;
                    case "ontem" -> today.minusDays(1);
                    case "anteontem" -> today.minusDays(2);
                    case "amanhã", "amanha" -> today.plusDays(1);
                    default -> LocalDate.parse(
                            dateText.chars().filter(c -> c == '/').count() == 1
                                    ? dateText + "/" + today.getYear() : dateText, DATE_FORMAT);
                };
            } catch (DateTimeParseException invalid) {
                return invalidDate();
            }
            details = remove(details, start, end);
        }
        if (date.getYear() < 1) {
            return invalidDate();
        }
        if (date.isAfter(today)) {
            return futureExpense();
        }
        if (DATE_HINT.matcher(details).find()) {
            return invalidDate();
        }

        var amounts = AMOUNT.matcher(details);
        if (!amounts.find()) {
            return new UnrecognizedMessage(GUIDE);
        }
        int amountStart = amounts.start();
        int amountEnd = amounts.end();
        BigDecimal amount = new BigDecimal(amounts.group(2).replace(" ", "").replace(',', '.'));
        if (amounts.group(1) != null || amount.signum() <= 0) {
            return new UnrecognizedMessage("O valor do gasto deve ser maior que zero.");
        }
        if (amount.precision() - amount.scale() > 17 || amounts.find()) {
            return new UnrecognizedMessage("Informe um único valor para o gasto, por exemplo R$ 25,50.");
        }
        details = remove(details, amountStart, amountEnd);

        var payment = PAYMENT.matcher(details);
        String method = "OTHER";
        int paymentStart = -1;
        int paymentEnd = -1;
        while (payment.find()) {
            if (payment.group(1) == null && !atEdge(details, payment.start(), payment.end())) {
                continue;
            }
            if (paymentStart >= 0) {
                return new UnrecognizedMessage("Encontrei mais de uma forma de pagamento. Informe só uma.");
            }
            paymentStart = payment.start();
            paymentEnd = payment.end();
            String label = payment.group(2);
            method = switch (label.substring(label.lastIndexOf(' ') + 1)) {
                case "pix" -> "PIX";
                case "dinheiro" -> "CASH";
                case "crédito", "credito" -> "CREDIT_CARD";
                case "débito", "debito" -> "DEBIT_CARD";
                default -> throw new IllegalStateException("Unexpected payment method");
            };
        }
        if (paymentStart >= 0) {
            details = remove(details, paymentStart, paymentEnd);
        }

        String category = details
                .replaceAll("[|;]+", " ")
                .replaceAll("\\s+", " ")
                .replaceAll("^[,\\s]+|[,\\s]+$", "")
                .replaceFirst("^(?:com|em|no|na|para|de)\\s+", "")
                .trim();
        if (category.isEmpty() || category.length() > 100 || category.matches("com|em|no|na|para|de")) {
            return new UnrecognizedMessage("Informe a categoria do gasto. " + GUIDE);
        }
        return new ParsedExpenseRegistration(amount.setScale(2), category.toUpperCase(Locale.ROOT), date, method);
    }

    private static String remove(String value, int start, int end) {
        return value.substring(0, start) + " " + value.substring(end);
    }

    private static boolean atEdge(String value, int start, int end) {
        String before = value.substring(0, start).stripTrailing();
        String after = value.substring(end).stripLeading();
        return before.isEmpty() || after.isEmpty()
                || ",;|".indexOf(before.charAt(before.length() - 1)) >= 0
                || ",;|".indexOf(after.charAt(0)) >= 0;
    }

    private static UnrecognizedMessage invalidDate() {
        return new UnrecognizedMessage("Essa data é inválida. Informe a data do gasto no formato dia/mês/ano.");
    }

    private static UnrecognizedMessage futureExpense() {
        return new UnrecognizedMessage("Só posso registrar gastos já realizados. Informe a data em que o gasto aconteceu.");
    }
}
