package com.financeiro.expense.expense.application;

import com.financeiro.expense.expense.domain.ExpenseRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GetExpenseTotalUseCaseTest {

    @Mock
    private ExpenseRepository expenseRepository;

    @Test
    void shouldCalculateTotalWithNormalizedCategory() {
        LocalDate startDate = LocalDate.of(2026, 9, 1);
        LocalDate endDate = LocalDate.of(2026, 9, 30);
        when(expenseRepository.sumAmountBy(
                "5511999999999",
                startDate,
                endDate,
                "FEIRA"
        )).thenReturn(new BigDecimal("149.80"));
        GetExpenseTotalUseCase useCase = new GetExpenseTotalUseCase(expenseRepository);

        ExpenseTotal result = useCase.execute(new GetExpenseTotalQuery(
                " 5511999999999 ",
                startDate,
                endDate,
                " feira "
        ));

        assertThat(result.userId()).isEqualTo("5511999999999");
        assertThat(result.category()).isEqualTo("FEIRA");
        assertThat(result.total()).isEqualByComparingTo("149.80");
        verify(expenseRepository).sumAmountBy(
                "5511999999999",
                startDate,
                endDate,
                "FEIRA"
        );
    }

    @Test
    void shouldRejectInvalidPeriod() {
        assertThatThrownBy(() -> new GetExpenseTotalQuery(
                "5511999999999",
                LocalDate.of(2026, 9, 30),
                LocalDate.of(2026, 9, 1),
                null
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("endDate must not be before startDate");
    }
}
