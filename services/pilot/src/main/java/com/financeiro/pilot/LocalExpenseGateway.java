package com.financeiro.pilot;

import com.financeiro.expense.expense.application.CreateExpenseCommand;
import com.financeiro.expense.expense.application.CreateExpenseUseCase;
import com.financeiro.expense.expense.application.GetExpenseTotalQuery;
import com.financeiro.expense.expense.application.GetExpenseTotalUseCase;
import com.financeiro.expense.expense.domain.Expense;
import com.financeiro.expense.expense.domain.PaymentMethod;
import com.financeiro.whatsapp.client.CategoryTotal;
import com.financeiro.whatsapp.client.CreateExpenseRequest;
import com.financeiro.whatsapp.client.ExpenseGateway;
import com.financeiro.whatsapp.client.ExpenseReportPage;
import com.financeiro.whatsapp.client.ExpenseResponse;
import com.financeiro.whatsapp.client.ExpenseTotalResponse;
import com.financeiro.whatsapp.exception.ExpenseServiceClientException;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.TransactionException;

import java.time.LocalDate;
import java.util.List;

@Component
public class LocalExpenseGateway implements ExpenseGateway {
    private final CreateExpenseUseCase createExpense;
    private final GetExpenseTotalUseCase getTotal;

    public LocalExpenseGateway(CreateExpenseUseCase createExpense, GetExpenseTotalUseCase getTotal) {
        this.createExpense = createExpense;
        this.getTotal = getTotal;
    }

    @Override
    public ExpenseResponse createExpense(CreateExpenseRequest request) {
        try {
            var command = new CreateExpenseCommand(
                    request.userId(), request.amount(), request.category(), request.description(),
                    request.expenseDate(), PaymentMethod.valueOf(request.paymentMethod()), request.whatsappMessageId()
            );
            Expense expense = createExpense.execute(command).expense();
            return new ExpenseResponse(
                    expense.id(), expense.userId(), expense.amount(), expense.category(), expense.description(),
                    expense.expenseDate(), expense.paymentMethod().name(), expense.whatsappMessageId(), expense.createdAt()
            );
        } catch (DataAccessException | TransactionException exception) {
            throw new ExpenseServiceClientException("Não foi possível registrar o gasto.", exception);
        }
    }

    @Override
    public ExpenseTotalResponse getTotal(String userId, LocalDate startDate, LocalDate endDate, String category) {
        try {
            var total = getTotal.execute(new GetExpenseTotalQuery(userId, startDate, endDate, category));
            return new ExpenseTotalResponse(total.userId(), total.startDate(), total.endDate(), total.category(), total.total());
        } catch (DataAccessException | TransactionException exception) {
            throw new ExpenseServiceClientException("Não foi possível consultar os gastos.", exception);
        }
    }

    @Override
    public List<CategoryTotal> getCategoryTotals(String userId, LocalDate startDate, LocalDate endDate) {
        try {
            return getTotal.byCategory(userId, startDate, endDate).stream()
                    .map(entry -> new CategoryTotal(entry.category(), entry.total()))
                    .toList();
        } catch (DataAccessException | TransactionException exception) {
            throw new ExpenseServiceClientException("Não foi possível consultar os gastos por categoria.", exception);
        }
    }

    @Override
    public ExpenseReportPage getReport(String userId, LocalDate startDate, LocalDate endDate, String category, int page) {
        try {
            var report = getTotal.report(new GetExpenseTotalQuery(userId, startDate, endDate, category), page);
            var entries = report.entries().stream()
                    .map(entry -> new ExpenseReportPage.Entry(
                            entry.expenseDate(), entry.category(), entry.amount(), entry.paymentMethod().name()
                    ))
                    .toList();
            return new ExpenseReportPage(entries, report.hasNext());
        } catch (DataAccessException | TransactionException exception) {
            throw new ExpenseServiceClientException("Não foi possível consultar o relatório de gastos.", exception);
        }
    }
}
