package com.expenseai.tracker.controller;

import com.expenseai.tracker.dto.ExpenseResponse;
import com.expenseai.tracker.dto.RecurringBillRequest;
import com.expenseai.tracker.dto.RecurringBillResponse;
import com.expenseai.tracker.security.CustomUserPrincipal;
import com.expenseai.tracker.service.RecurringBillService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/bills")
public class RecurringBillController {

    private final RecurringBillService billService;

    public RecurringBillController(RecurringBillService billService) {
        this.billService = billService;
    }

    @GetMapping
    public ResponseEntity<List<RecurringBillResponse>> list(@AuthenticationPrincipal CustomUserPrincipal principal) {
        return ResponseEntity.ok(billService.listForUser(principal.getId()));
    }

    @PostMapping
    public ResponseEntity<RecurringBillResponse> create(
        @AuthenticationPrincipal CustomUserPrincipal principal,
        @Valid @RequestBody RecurringBillRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(billService.create(principal.getId(), request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<RecurringBillResponse> update(
        @AuthenticationPrincipal CustomUserPrincipal principal,
        @PathVariable Long id,
        @Valid @RequestBody RecurringBillRequest request
    ) {
        return ResponseEntity.ok(billService.update(principal.getId(), id, request));
    }

    @PatchMapping("/{id}/toggle")
    public ResponseEntity<RecurringBillResponse> toggle(
        @AuthenticationPrincipal CustomUserPrincipal principal,
        @PathVariable Long id
    ) {
        return ResponseEntity.ok(billService.toggleActive(principal.getId(), id));
    }

    @PostMapping("/{id}/pay-now")
    public ResponseEntity<ExpenseResponse> payNow(
        @AuthenticationPrincipal CustomUserPrincipal principal,
        @PathVariable Long id
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(billService.payNow(principal.getId(), id));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
        @AuthenticationPrincipal CustomUserPrincipal principal,
        @PathVariable Long id
    ) {
        billService.delete(principal.getId(), id);
        return ResponseEntity.noContent().build();
    }
}
