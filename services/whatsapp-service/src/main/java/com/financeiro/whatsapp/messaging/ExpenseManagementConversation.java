package com.financeiro.whatsapp.messaging;

import com.financeiro.whatsapp.client.ExpenseManagementGateway;
import com.financeiro.whatsapp.client.ExpenseManagementGateway.Choice;
import com.financeiro.whatsapp.client.ExpenseManagementGateway.Draft;
import com.financeiro.whatsapp.client.ExpenseManagementGateway.Operation;
import com.financeiro.whatsapp.client.WhatsAppGraphApiClient;
import com.financeiro.whatsapp.client.WhatsAppGraphApiClient.ListRow;
import com.financeiro.whatsapp.exception.ExpenseServiceClientException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

@Service
public class ExpenseManagementConversation {
    private static final String DELETE_VERBS = "apague|delete|exclua|exlua|apagar|deletar|excluir";
    private static final String EDIT_VERBS = "corrija|corrigir|edite|editar";
    private static final Pattern LATEST = Pattern.compile(
            "^(?:quero )?(?:" + DELETE_VERBS + ") (?:o )?ultimo gasto$"
    );
    private static final Pattern BY_DATE = Pattern.compile(
            "^(?:quero )?(?<verb>" + DELETE_VERBS + "|" + EDIT_VERBS + ") "
                    + "(?:um |o )?gasto (?:do dia |de )?(?<date>\\d{1,2}/\\d{1,2}/\\d{4})$"
    );
    private static final Pattern AMOUNT = Pattern.compile("^(?:novo valor\\s*:?\\s*)?(\\d{1,17}(?:[.,]\\d{1,2})?)$");
    private static final DateTimeFormatter DATE_INPUT =
            DateTimeFormatter.ofPattern("d/M/uuuu").withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter DATE_OUTPUT = DateTimeFormatter.ofPattern("dd/MM/uuuu");
    private static final int EXPENSES_PER_LIST = 9;
    private static final String EXPIRED = "Esta seleção expirou ou o gasto mudou. Peça uma nova lista para continuar.";
    private final ExpenseManagementGateway expenses;
    private final ExpenseActionToken tokens;
    private final WhatsAppGraphApiClient whatsapp;

    public ExpenseManagementConversation(ExpenseManagementGateway expenses, ExpenseActionToken tokens,
                                         WhatsAppGraphApiClient whatsapp) {
        this.expenses = expenses;
        this.tokens = tokens;
        this.whatsapp = whatsapp;
    }

    public boolean handleText(String user, String text) {
        String command = Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replaceAll("\\s+", " ").trim().replaceFirst("[.!?]+$", "");
        var dateCommand = BY_DATE.matcher(command);
        var value = AMOUNT.matcher(command);
        try {
            if (LATEST.matcher(command).matches()) {
                var latest = expenses.choices(user, null, 0);
                if (latest.isEmpty()) {
                    whatsapp.sendTextMessage(user, "Não encontrei gastos para excluir.");
                } else {
                    var expense = latest.getFirst();
                    begin(user, expense.id(), expense.revision(), Operation.DELETE);
                }
                return true;
            }
            if (dateCommand.matches()) {
                try {
                    LocalDate date = LocalDate.parse(dateCommand.group("date"), DATE_INPUT);
                    Operation operation = dateCommand.group("verb").matches(EDIT_VERBS)
                            ? Operation.EDIT : Operation.DELETE;
                    list(user, date, 0, operation);
                } catch (DateTimeParseException invalid) {
                    whatsapp.sendTextMessage(user, "Informe uma data válida no formato dia/mês/ano.");
                }
                return true;
            }
            if (value.matches()) {
                var draft = expenses.currentEdit(user);
                if (draft.isPresent()) {
                    var amount = new BigDecimal(value.group(1).replace(',', '.')).setScale(2);
                    if (amount.signum() == 0) {
                        whatsapp.sendTextMessage(user, "O novo valor deve ser maior que zero.");
                    } else {
                        confirmPrompt(user, draft.get(), amount);
                    }
                    return true;
                }
            }
            return false;
        } catch (ExpenseServiceClientException unavailable) {
            whatsapp.sendTextMessage(user, "Não consegui acessar seus gastos agora. Tente novamente em instantes.");
            return true;
        }
    }

    public void handleAction(String user, String id) {
        var selected = tokens.read(user, id);
        if (selected.isEmpty()) {
            whatsapp.sendTextMessage(user, EXPIRED);
            return;
        }
        var action = selected.get();
        String[] fields = action.data().split(",", -1);
        try {
            switch (action.name()) {
                case "page-edit", "page-delete" ->
                        list(user, LocalDate.parse(fields[0]), Integer.parseInt(fields[1]), operation(action.name()));
                case "choose-edit", "choose-delete" ->
                        begin(user, UUID.fromString(fields[0]), Long.parseLong(fields[1]), operation(action.name()));
                case "confirm-edit", "confirm-delete" -> {
                    Operation operation = operation(action.name());
                    BigDecimal amount = operation == Operation.EDIT ? new BigDecimal(fields[1]) : null;
                    boolean changed = expenses.confirm(user, UUID.fromString(fields[0]), operation, amount);
                    String result = operation == Operation.DELETE ? "Gasto excluído." : "Gasto corrigido para " + money(amount) + ".";
                    whatsapp.sendTextMessage(user, changed ? result : EXPIRED);
                }
                case "cancel" -> {
                    boolean canceled = expenses.cancel(user, UUID.fromString(fields[0]));
                    whatsapp.sendTextMessage(user, canceled ? "Alteração cancelada." : EXPIRED);
                }
                default -> whatsapp.sendTextMessage(user, EXPIRED);
            }
        } catch (ExpenseServiceClientException unavailable) {
            whatsapp.sendTextMessage(user, "Não consegui acessar seus gastos agora. Tente novamente em instantes.");
        }
    }

    private void list(String user, LocalDate date, int page, Operation operation) {
        var found = expenses.choices(user, date, page);
        if (found.isEmpty()) {
            whatsapp.sendTextMessage(user, "Não encontrei gastos nessa lista. Peça os gastos de outra data ou volte à primeira página.");
            return;
        }
        String action = operation.name().toLowerCase(Locale.ROOT);
        var rows = new ArrayList<ListRow>();
        for (Choice choice : found.stream().limit(EXPENSES_PER_LIST).toList()) {
            rows.add(new ListRow(
                    tokens.issue(user, "choose-" + action, choice.id() + "," + choice.revision()),
                    truncate(money(choice.amount()) + " · " + choice.category(), 24),
                    truncate(choice.category() + " · " + payment(choice.paymentMethod()), 72)));
        }
        if (found.size() > EXPENSES_PER_LIST) {
            rows.add(new ListRow(tokens.issue(user, "page-" + action, date + "," + (page + 1)),
                    "Próxima página", "Veja mais gastos dessa data"));
        }
        if (page > 0 && rows.size() < 10) {
            rows.add(new ListRow(tokens.issue(user, "page-" + action, date + "," + (page - 1)),
                    "Página anterior", "Volte aos gastos anteriores da lista"));
        }
        String verb = operation == Operation.DELETE ? "excluir" : "corrigir";
        whatsapp.sendList(user, "Escolha o gasto de " + DATE_OUTPUT.format(date) + " que você quer " + verb + ".", rows);
    }

    private void begin(String user, UUID expenseId, long revision, Operation operation) {
        var selected = expenses.begin(user, expenseId, revision, operation);
        if (selected.isEmpty()) {
            whatsapp.sendTextMessage(user, EXPIRED);
            return;
        }
        var draft = selected.get();
        if (operation == Operation.DELETE) {
            confirmPrompt(user, draft, null);
        } else {
            whatsapp.sendButtons(user, "Gasto selecionado\n" + describe(draft.expense())
                    + "\n\nEnvie somente o novo valor, por exemplo 32,50.",
                    null, null, tokens.issue(user, "cancel", draft.id().toString()));
        }
    }

    private void confirmPrompt(String user, Draft draft, BigDecimal amount) {
        boolean deletion = draft.operation() == Operation.DELETE;
        String operation = deletion ? "delete" : "edit";
        String details = deletion ? "Excluir este gasto?\n" : "Confirmar correção?\n";
        details += describe(draft.expense());
        if (!deletion) {
            details += "\nNovo valor: " + money(amount);
        }
        String data = draft.id() + (deletion ? "" : "," + amount.toPlainString());
        whatsapp.sendButtons(user, details, tokens.issue(user, "confirm-" + operation, data),
                deletion ? "Confirmar exclusão" : "Confirmar correção",
                tokens.issue(user, "cancel", draft.id().toString()));
    }

    private String describe(Choice expense) {
        return DATE_OUTPUT.format(expense.expenseDate()) + " · " + expense.category()
                + " · " + money(expense.amount()) + " · " + payment(expense.paymentMethod());
    }

    private Operation operation(String name) {
        return name.endsWith("edit") ? Operation.EDIT : Operation.DELETE;
    }

    private String payment(String method) {
        return switch (method) {
            case "PIX" -> "Pix";
            case "CREDIT_CARD" -> "Cartão de crédito";
            case "DEBIT_CARD" -> "Cartão de débito";
            case "CASH" -> "Dinheiro";
            case null, default -> "não informado";
        };
    }

    private String money(BigDecimal value) {
        return "R$ " + value.setScale(2).toPlainString().replace('.', ',');
    }

    private String truncate(String value, int length) {
        return value.length() <= length ? value : value.substring(0,
                Character.isHighSurrogate(value.charAt(length - 2)) ? length - 2 : length - 1) + "…";
    }
}
