package com.financeiro.expense.expense.api;

import com.financeiro.expense.expense.application.CreateExpenseCommand;
import com.financeiro.expense.expense.application.CreateExpenseResult;
import com.financeiro.expense.expense.application.CreateExpenseUseCase;
import com.financeiro.expense.expense.application.ExpenseTotal;
import com.financeiro.expense.expense.application.GetExpenseTotalQuery;
import com.financeiro.expense.expense.application.GetExpenseTotalUseCase;
import com.financeiro.expense.expense.domain.Expense;
import com.financeiro.expense.expense.domain.PaymentMethod;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ExpenseControllerTest {

    @Mock
    private CreateExpenseUseCase useCase;

    @Mock
    private GetExpenseTotalUseCase getExpenseTotalUseCase;

    private ExpenseController controller;

    @BeforeEach
    void setUp() {
        controller = new ExpenseController(useCase, getExpenseTotalUseCase);
    }

    @Test
    void shouldReturnCreatedForNewExpense() {
        Expense expense = expense();
        when(useCase.execute(any(CreateExpenseCommand.class)))
                .thenReturn(new CreateExpenseResult(expense, true));

        ResponseEntity<ExpenseResponse> response = controller.create(validRequest());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().id()).isEqualTo(expense.id());

        ArgumentCaptor<CreateExpenseCommand> commandCaptor =
                ArgumentCaptor.forClass(CreateExpenseCommand.class);
        verify(useCase).execute(commandCaptor.capture());
        assertThat(commandCaptor.getValue().paymentMethod()).isEqualTo(PaymentMethod.PIX);
    }

    @Test
    void shouldReturnOkWhenExpenseAlreadyExists() {
        when(useCase.execute(any(CreateExpenseCommand.class)))
                .thenReturn(new CreateExpenseResult(expense(), false));

        ResponseEntity<ExpenseResponse> response = controller.create(validRequest());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    void shouldValidateRequiredRequestFields() {
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        CreateExpenseRequest invalidRequest = new CreateExpenseRequest(
                " ",
                BigDecimal.ZERO,
                " ",
                null,
                null,
                null,
                " "
        );

        assertThat(validator.validate(invalidRequest))
                .extracting(violation -> violation.getPropertyPath().toString())
                .containsExactlyInAnyOrder(
                        "userId",
                        "amount",
                        "category",
                        "expenseDate",
                        "paymentMethod",
                        "whatsappMessageId"
                );
    }

    @Test
    void shouldReturnTotalForCategoryAndPeriod() {
        LocalDate startDate = LocalDate.of(2026, 9, 1);
        LocalDate endDate = LocalDate.of(2026, 9, 30);
        when(getExpenseTotalUseCase.execute(any(GetExpenseTotalQuery.class)))
                .thenReturn(new ExpenseTotal(
                        "5511999999999",
                        startDate,
                        endDate,
                        "FEIRA",
                        new BigDecimal("149.80")
                ));

        ExpenseTotalResponse response = controller.getTotal(
                "5511999999999",
                startDate,
                endDate,
                " feira "
        );

        assertThat(response.total()).isEqualByComparingTo("149.80");
        assertThat(response.category()).isEqualTo("FEIRA");

        ArgumentCaptor<GetExpenseTotalQuery> queryCaptor =
                ArgumentCaptor.forClass(GetExpenseTotalQuery.class);
        verify(getExpenseTotalUseCase).execute(queryCaptor.capture());
        assertThat(queryCaptor.getValue().category()).isEqualTo("FEIRA");
    }

    private CreateExpenseRequest validRequest() {
        return new CreateExpenseRequest(
                "5511999999999",
                new BigDecimal("49.90"),
                "feira",
                "Compras da semana",
                LocalDate.of(2026, 9, 19),
                PaymentMethod.PIX,
                "message-001"
        );
    }

    private Expense expense() {
        return Expense.create(
                "5511999999999",
                new BigDecimal("49.90"),
                "FEIRA",
                "Compras da semana",
                LocalDate.of(2026, 9, 19),
                PaymentMethod.PIX,
                "message-001",
                Instant.parse("2026-09-19T12:00:00Z")
        );
    }
}
