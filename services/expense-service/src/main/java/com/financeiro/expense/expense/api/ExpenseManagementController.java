package com.financeiro.expense.expense.api;

import com.financeiro.expense.expense.application.ExpenseManagementService;
import com.financeiro.expense.expense.application.ExpenseManagementService.Choice;
import com.financeiro.expense.expense.application.ExpenseManagementService.Draft;
import com.financeiro.expense.expense.application.ExpenseManagementService.Operation;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/expenses/management")
public class ExpenseManagementController {
    private final ExpenseManagementService service;

    public ExpenseManagementController(ExpenseManagementService service) {
        this.service = service;
    }

    @GetMapping("/choices")
    public List<Choice> choices(@RequestParam String userId, @RequestParam(required = false) LocalDate date,
                                @RequestParam(defaultValue = "0") int page) {
        return service.choices(userId, date, page);
    }

    @PostMapping("/drafts")
    public Draft begin(@RequestParam String userId, @RequestBody Selection selection) {
        return service.begin(userId, selection.id(), selection.revision(), selection.operation()).orElse(null);
    }

    @GetMapping("/drafts")
    public Draft currentEdit(@RequestParam String userId) {
        return service.currentEdit(userId).orElse(null);
    }

    @PatchMapping("/drafts/{id}/expense")
    public boolean edit(@RequestParam String userId, @PathVariable UUID id, @RequestBody Correction correction) {
        return service.confirm(userId, id, Operation.EDIT, correction.amount());
    }

    @DeleteMapping("/drafts/{id}/expense")
    public boolean delete(@RequestParam String userId, @PathVariable UUID id) {
        return service.confirm(userId, id, Operation.DELETE, null);
    }

    @DeleteMapping("/drafts/{id}")
    public boolean cancel(@RequestParam String userId, @PathVariable UUID id) {
        return service.cancel(userId, id);
    }

    public record Selection(UUID id, long revision, Operation operation) {}
    public record Correction(BigDecimal amount) {}
}
