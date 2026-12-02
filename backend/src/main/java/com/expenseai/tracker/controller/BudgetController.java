package com.expenseai.tracker.controller;

import com.expenseai.tracker.dto.BudgetRequest;
import com.expenseai.tracker.dto.BudgetResponse;
import com.expenseai.tracker.security.CustomUserPrincipal;
import com.expenseai.tracker.service.BudgetService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/budgets")
public class BudgetController {

    private final BudgetService budgetService;

    public BudgetController(BudgetService budgetService) {
        this.budgetService = budgetService;
    }

    @GetMapping
    public ResponseEntity<List<BudgetResponse>> list(
        @AuthenticationPrincipal CustomUserPrincipal principal,
        @RequestParam(required = false) String month
    ) {
        return ResponseEntity.ok(budgetService.listForMonth(principal.getId(), month));
    }

    @PostMapping
    public ResponseEntity<BudgetResponse> upsert(
        @AuthenticationPrincipal CustomUserPrincipal principal,
        @Valid @RequestBody BudgetRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(budgetService.upsert(principal.getId(), request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
        @AuthenticationPrincipal CustomUserPrincipal principal,
        @PathVariable Long id
    ) {
        budgetService.delete(principal.getId(), id);
        return ResponseEntity.noContent().build();
    }
}
