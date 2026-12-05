package com.financeiro.expense.expense.api;

import com.financeiro.expense.expense.application.CreateExpenseResult;
import com.financeiro.expense.expense.application.CreateExpenseUseCase;
import com.financeiro.expense.expense.application.GetExpenseTotalQuery;
import com.financeiro.expense.expense.application.GetExpenseTotalUseCase;
import com.financeiro.expense.expense.domain.CategoryTotal;
import com.financeiro.expense.expense.domain.ExpenseReportPage;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/expenses")
public class ExpenseController {

    private final CreateExpenseUseCase createExpenseUseCase;
    private final GetExpenseTotalUseCase getExpenseTotalUseCase;

    public ExpenseController(
            CreateExpenseUseCase createExpenseUseCase,
            GetExpenseTotalUseCase getExpenseTotalUseCase
    ) {
        this.createExpenseUseCase = createExpenseUseCase;
        this.getExpenseTotalUseCase = getExpenseTotalUseCase;
    }

    @PostMapping
    public ResponseEntity<ExpenseResponse> create(@Valid @RequestBody CreateExpenseRequest request) {
        CreateExpenseResult result = createExpenseUseCase.execute(request.toCommand());
        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status)
                .body(ExpenseResponse.fromDomain(result.expense()));
    }

    @GetMapping("/total")
    public ExpenseTotalResponse getTotal(
            @RequestParam String userId,
            @RequestParam LocalDate startDate,
            @RequestParam LocalDate endDate,
            @RequestParam(required = false) String category
    ) {
        GetExpenseTotalQuery query = new GetExpenseTotalQuery(
                userId,
                startDate,
                endDate,
                category
        );
        return ExpenseTotalResponse.from(getExpenseTotalUseCase.execute(query));
    }

    @GetMapping("/totals-by-category")
    public List<CategoryTotal> getTotalsByCategory(
            @RequestParam String userId,
            @RequestParam LocalDate startDate,
            @RequestParam LocalDate endDate
    ) {
        return getExpenseTotalUseCase.byCategory(userId, startDate, endDate);
    }

    @GetMapping("/report")
    public ExpenseReportPage getReport(
            @RequestParam String userId,
            @RequestParam LocalDate startDate,
            @RequestParam LocalDate endDate,
            @RequestParam(required = false) String category,
            @RequestParam(defaultValue = "1") int page
    ) {
        return getExpenseTotalUseCase.report(new GetExpenseTotalQuery(userId, startDate, endDate, category), page);
    }
}
