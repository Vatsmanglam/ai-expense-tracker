package com.expenseai.tracker.controller;

import com.expenseai.tracker.dto.CsvImportResponse;
import com.expenseai.tracker.dto.ExpenseRequest;
import com.expenseai.tracker.dto.ExpenseResponse;
import com.expenseai.tracker.dto.PagedResponse;
import com.expenseai.tracker.entity.ExpenseSource;
import com.expenseai.tracker.security.CustomUserPrincipal;
import com.expenseai.tracker.service.ExpenseService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/expenses")
public class ExpenseController {

    private final ExpenseService expenseService;

    public ExpenseController(ExpenseService expenseService) {
        this.expenseService = expenseService;
    }

    @PostMapping
    public ResponseEntity<ExpenseResponse> create(
        @AuthenticationPrincipal CustomUserPrincipal principal,
        @Valid @RequestBody ExpenseRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(expenseService.create(principal.getId(), request, ExpenseSource.MANUAL, null));
    }

    @GetMapping
    public ResponseEntity<PagedResponse<ExpenseResponse>> list(
        @AuthenticationPrincipal CustomUserPrincipal principal,
        @RequestParam(required = false) String month,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
        @RequestParam(required = false) Long categoryId,
        @RequestParam(required = false) String search,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int size
    ) {
        return ResponseEntity.ok(
            expenseService.list(principal.getId(), month, startDate, endDate, categoryId, search, page, size)
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<ExpenseResponse> getById(
        @AuthenticationPrincipal CustomUserPrincipal principal,
        @PathVariable Long id
    ) {
        return ResponseEntity.ok(expenseService.getById(principal.getId(), id));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ExpenseResponse> update(
        @AuthenticationPrincipal CustomUserPrincipal principal,
        @PathVariable Long id,
        @Valid @RequestBody ExpenseRequest request
    ) {
        return ResponseEntity.ok(expenseService.update(principal.getId(), id, request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
        @AuthenticationPrincipal CustomUserPrincipal principal,
        @PathVariable Long id
    ) {
        expenseService.delete(principal.getId(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/import-csv", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<CsvImportResponse> importCsv(
        @AuthenticationPrincipal CustomUserPrincipal principal,
        @RequestParam("file") MultipartFile file
    ) {
        return ResponseEntity.ok(expenseService.importCsv(principal.getId(), file));
    }
}
