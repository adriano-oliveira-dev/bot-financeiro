package com.financeiro.expense.expense.application;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class ExpenseManagementService {
    private static final int LIST_PAGE_SIZE = 9;
    private static final String EXPENSE_COLUMNS = "id, revision, expense_date, category, amount, payment_method";
    private static final RowMapper<Choice> CHOICE = (row, n) -> new Choice(
            row.getObject("id", UUID.class), row.getLong("revision"),
            row.getObject("expense_date", LocalDate.class), row.getString("category"),
            row.getBigDecimal("amount"), row.getString("payment_method")
    );

    private final JdbcTemplate jdbc;
    private final Clock clock;

    public ExpenseManagementService(JdbcTemplate jdbc, Clock clock) {
        this.jdbc = jdbc;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<Choice> choices(String userId, LocalDate date, int page) {
        if (page < 0 || page > Integer.MAX_VALUE / LIST_PAGE_SIZE) {
            throw new IllegalArgumentException("page is out of range");
        }
        String active = "SELECT " + EXPENSE_COLUMNS + " FROM expenses WHERE user_id = ? AND deleted_at IS NULL";
        if (date == null) {
            return jdbc.query(active + " ORDER BY created_at DESC, id LIMIT 1", CHOICE, userId);
        }
        return jdbc.query(active + " AND expense_date = ? ORDER BY created_at DESC, id LIMIT ? OFFSET ?",
                CHOICE, userId, date, LIST_PAGE_SIZE + 1, page * LIST_PAGE_SIZE);
    }

    @Transactional
    public Optional<Draft> begin(String userId, UUID expenseId, long revision, Operation operation) {
        var expense = jdbc.query("SELECT " + EXPENSE_COLUMNS + """
                 FROM expenses WHERE id = ? AND user_id = ? AND revision = ? AND deleted_at IS NULL
                """, CHOICE, expenseId, userId, revision).stream().findFirst();
        if (expense.isEmpty()) {
            return Optional.empty();
        }
        UUID draftId = UUID.randomUUID();
        OffsetDateTime expires = clock.instant().plusSeconds(600).atOffset(ZoneOffset.UTC);
        Object[] fields = {draftId, expenseId, revision, operation.name(), expires, userId};
        String update = """
                UPDATE expense_change_drafts
                SET draft_id = ?, expense_id = ?, revision = ?, operation = ?, expires_at = ?
                WHERE user_id = ?
                """;
        if (jdbc.update(update, fields) == 0 && jdbc.update("""
                INSERT INTO expense_change_drafts (draft_id, expense_id, revision, operation, expires_at, user_id)
                VALUES (?, ?, ?, ?, ?, ?) ON CONFLICT DO NOTHING
                """, fields) == 0) {
            jdbc.update(update, fields);
        }
        return Optional.of(new Draft(draftId, operation, expense.get()));
    }

    @Transactional(readOnly = true)
    public Optional<Draft> currentEdit(String userId) {
        return jdbc.query("""
                SELECT e.id, e.revision, e.expense_date, e.category, e.amount, e.payment_method, d.draft_id
                FROM expense_change_drafts d JOIN expenses e ON e.id = d.expense_id
                WHERE d.user_id = ? AND e.user_id = d.user_id AND d.operation = 'EDIT'
                  AND d.expires_at > ? AND e.deleted_at IS NULL AND e.revision = d.revision
                """, (row, n) -> new Draft(row.getObject("draft_id", UUID.class), Operation.EDIT,
                CHOICE.mapRow(row, n)), userId, now()).stream().findFirst();
    }

    @Transactional
    public boolean confirm(String userId, UUID draftId, Operation operation, BigDecimal amount) {
        if (operation == Operation.EDIT
                && (amount == null || amount.signum() <= 0 || amount.scale() > 2
                || amount.precision() - amount.scale() > 17)) {
            throw new IllegalArgumentException("invalid expense amount");
        }
        var selection = jdbc.query("""
                SELECT expense_id, revision FROM expense_change_drafts
                WHERE user_id = ? AND draft_id = ? AND operation = ? AND expires_at > ?
                FOR UPDATE
                """, (row, n) -> new VersionedExpense(row.getObject("expense_id", UUID.class),
                row.getLong("revision")), userId, draftId, operation.name(), now()).stream().findFirst();
        if (selection.isEmpty()) {
            return false;
        }
        VersionedExpense expense = selection.get();
        String field = operation == Operation.DELETE ? "deleted_at" : "amount";
        Object value = operation == Operation.DELETE ? now() : amount;
        int changed = jdbc.update("UPDATE expenses SET " + field + """
                 = ?, revision = revision + 1
                 WHERE id = ? AND user_id = ? AND revision = ? AND deleted_at IS NULL
                """, value, expense.id(), userId, expense.revision());
        cancel(userId, draftId);
        return changed == 1;
    }

    public boolean cancel(String userId, UUID draftId) {
        return jdbc.update("DELETE FROM expense_change_drafts WHERE user_id = ? AND draft_id = ?",
                userId, draftId) == 1;
    }

    private OffsetDateTime now() {
        return Instant.now(clock).atOffset(ZoneOffset.UTC);
    }

    public enum Operation { EDIT, DELETE }

    public record Choice(UUID id, long revision, LocalDate expenseDate, String category,
                         BigDecimal amount, String paymentMethod) {}

    public record Draft(UUID id, Operation operation, Choice expense) {}

    private record VersionedExpense(UUID id, long revision) {}
}
