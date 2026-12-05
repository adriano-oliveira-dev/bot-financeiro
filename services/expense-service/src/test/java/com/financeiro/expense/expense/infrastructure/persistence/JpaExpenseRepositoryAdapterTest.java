package com.financeiro.expense.expense.infrastructure.persistence;

import com.financeiro.expense.expense.application.ExpenseManagementService;
import com.financeiro.expense.expense.domain.CategoryTotal;
import com.financeiro.expense.expense.domain.Expense;
import com.financeiro.expense.expense.domain.ExpenseRepository;
import com.financeiro.expense.expense.domain.PaymentMethod;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class JpaExpenseRepositoryAdapterTest {

    @Autowired
    private ExpenseRepository expenseRepository;

    @Autowired
    private ExpenseManagementService management;

    @Test
    void shouldSaveAndFindExpense() {
        Expense expense = createExpense("message-001");

        Expense savedExpense = expenseRepository.save(expense);

        assertThat(expenseRepository.findById(savedExpense.id()))
                .contains(savedExpense);
        assertThat(expenseRepository.existsByWhatsappMessageId("message-001"))
                .isTrue();
    }

    @Test
    void shouldRejectDuplicatedWhatsappMessageId() {
        expenseRepository.save(createExpense("duplicated-message"));

        assertThatThrownBy(() -> expenseRepository.save(createExpense("duplicated-message")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void shouldSumOnlyExpensesFromUserPeriodAndOptionalCategory() {
        expenseRepository.save(createExpense(
                "user-1", "10.00", "FEIRA", LocalDate.of(2026, 9, 1), "sum-1"
        ));
        expenseRepository.save(createExpense(
                "user-1", "20.50", "FEIRA", LocalDate.of(2026, 9, 30), "sum-2"
        ));
        expenseRepository.save(createExpense(
                "user-1", "7.25", "TRANSPORTE", LocalDate.of(2026, 9, 15), "sum-3"
        ));
        expenseRepository.save(createExpense(
                "user-1", "100.00", "FEIRA", LocalDate.of(2026, 10, 1), "sum-4"
        ));
        expenseRepository.save(createExpense(
                "user-2", "200.00", "FEIRA", LocalDate.of(2026, 9, 15), "sum-5"
        ));

        BigDecimal generalTotal = expenseRepository.sumAmountBy(
                "user-1",
                LocalDate.of(2026, 9, 1),
                LocalDate.of(2026, 9, 30),
                null
        );
        BigDecimal categoryTotal = expenseRepository.sumAmountBy(
                "user-1",
                LocalDate.of(2026, 9, 1),
                LocalDate.of(2026, 9, 30),
                "FEIRA"
        );
        BigDecimal emptyTotal = expenseRepository.sumAmountBy(
                "user-without-expenses",
                LocalDate.of(2026, 9, 1),
                LocalDate.of(2026, 9, 30),
                null
        );

        assertThat(generalTotal).isEqualByComparingTo("37.75");
        assertThat(categoryTotal).isEqualByComparingTo("30.50");
        assertThat(emptyTotal).isEqualByComparingTo("0.00");

        List<CategoryTotal> byCategory = expenseRepository.sumByCategory(
                "user-1", LocalDate.of(2026, 9, 1), LocalDate.of(2026, 9, 30)
        );
        assertThat(byCategory).containsExactly(
                new CategoryTotal("FEIRA", new BigDecimal("30.50")),
                new CategoryTotal("TRANSPORTE", new BigDecimal("7.25"))
        );
    }

    @Test
    void shouldPageReportsWithoutMergingSameDayExpenses() {
        LocalDate date = LocalDate.of(2026, 9, 30);
        expenseRepository.save(createExpense("report-user", "11.00", "FEIRA", date, "report-1"));
        expenseRepository.save(createExpense("report-user", "9.00", "FEIRA", date, "report-2"));
        expenseRepository.save(createExpense("report-user", "12.00", "TRANSPORTE", date, "report-3"));
        expenseRepository.save(createExpense("another-user", "99.00", "FEIRA", date, "report-4"));
        expenseRepository.save(createExpense("report-user", "90.00", "FEIRA", date.plusDays(1), "report-5"));

        var first = expenseRepository.findReport("report-user", date, date, "FEIRA", 0, 1);
        var second = expenseRepository.findReport("report-user", date, date, "FEIRA", 1, 1);

        assertThat(first.hasNext()).isTrue();
        assertThat(second.hasNext()).isFalse();
        assertThat(first.entries()).hasSize(1);
        assertThat(second.entries()).hasSize(1);
        assertThat(List.of(first.entries().getFirst().amount(), second.entries().getFirst().amount()))
                .containsExactlyInAnyOrder(new BigDecimal("11.00"), new BigDecimal("9.00"));
        assertThat(first.entries().getFirst().expenseDate()).isEqualTo(date);
        assertThat(first.entries().getFirst().paymentMethod()).isEqualTo(PaymentMethod.PIX);
    }

    @Test
    void shouldOnlyChangeSelectedExpenseAndKeepDeletedMessageIdentity() {
        var date = LocalDate.of(2026, 9, 12);
        var expense = expenseRepository.save(createExpense("owner", "33.00", "FEIRA", date, "managed-1"));
        expenseRepository.save(createExpense("other", "20.00", "FEIRA", date, "managed-2"));

        var edit = management.begin("owner", expense.id(), 0, ExpenseManagementService.Operation.EDIT).orElseThrow();
        assertThat(management.confirm("other", edit.id(), edit.operation(), new BigDecimal("32.50"))).isFalse();
        assertThat(management.confirm("owner", edit.id(), edit.operation(), new BigDecimal("32.50"))).isTrue();
        assertThat(management.confirm("owner", edit.id(), edit.operation(), new BigDecimal("32.50"))).isFalse();

        var changed = management.choices("owner", date, 0).getFirst();
        assertThat(changed.amount()).isEqualByComparingTo("32.50");
        var deletion = management.begin("owner", changed.id(), changed.revision(),
                ExpenseManagementService.Operation.DELETE).orElseThrow();
        assertThat(management.confirm("owner", deletion.id(), deletion.operation(), null)).isTrue();

        assertThat(expenseRepository.sumAmountBy("owner", date, date, null)).isZero();
        assertThat(expenseRepository.sumByCategory("owner", date, date)).isEmpty();
        assertThat(expenseRepository.findReport("owner", date, date, null, 0, 20).entries()).isEmpty();
        assertThat(expenseRepository.findByWhatsappMessageId("managed-1")).isPresent();
        assertThat(management.choices("other", date, 0)).hasSize(1);
    }

    private Expense createExpense(String whatsappMessageId) {
        return createExpense(
                "5511999999999",
                "49.90",
                "FEIRA",
                LocalDate.of(2026, 9, 19),
                whatsappMessageId
        );
    }

    private Expense createExpense(
            String userId,
            String amount,
            String category,
            LocalDate expenseDate,
            String whatsappMessageId
    ) {
        return Expense.create(
                userId,
                new BigDecimal(amount),
                category,
                "Compras da semana",
                expenseDate,
                PaymentMethod.PIX,
                whatsappMessageId,
                Instant.parse("2026-09-19T12:00:00Z")
        );
    }
}
