package com.expenseai.tracker.controller;

import com.expenseai.tracker.dto.AiChatRequest;
import com.expenseai.tracker.dto.AiChatResponse;
import com.expenseai.tracker.dto.AiInsightResponse;
import com.expenseai.tracker.dto.AiInsightsGenerateResponse;
import com.expenseai.tracker.dto.AiParseRequest;
import com.expenseai.tracker.dto.AiParseResponse;
import com.expenseai.tracker.dto.AiStatusResponse;
import com.expenseai.tracker.security.CustomUserPrincipal;
import com.expenseai.tracker.service.AiExpenseService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final AiExpenseService aiExpenseService;

    public AiController(AiExpenseService aiExpenseService) {
        this.aiExpenseService = aiExpenseService;
    }

    @GetMapping("/status")
    public ResponseEntity<AiStatusResponse> status() {
        return ResponseEntity.ok(aiExpenseService.getStatus());
    }

    @PostMapping("/parse-expense")
    public ResponseEntity<AiParseResponse> parseExpense(
        @AuthenticationPrincipal CustomUserPrincipal principal,
        @Valid @RequestBody AiParseRequest request
    ) {
        return ResponseEntity.ok(aiExpenseService.parseNaturalLanguage(principal.getId(), request));
    }

    @PostMapping(value = "/scan-receipt", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<AiParseResponse> scanReceipt(
        @AuthenticationPrincipal CustomUserPrincipal principal,
        @RequestParam("image") MultipartFile image,
        @RequestParam(defaultValue = "false") boolean autoSave
    ) {
        return ResponseEntity.ok(aiExpenseService.scanReceipt(principal.getId(), image, autoSave));
    }

    @GetMapping("/insights")
    public ResponseEntity<List<AiInsightResponse>> listInsights(
        @AuthenticationPrincipal CustomUserPrincipal principal,
        @RequestParam(required = false) String month
    ) {
        return ResponseEntity.ok(aiExpenseService.listInsights(principal.getId(), month));
    }

    @PostMapping("/insights/generate")
    public ResponseEntity<AiInsightsGenerateResponse> generateInsights(
        @AuthenticationPrincipal CustomUserPrincipal principal,
        @RequestParam(required = false) String month
    ) {
        return ResponseEntity.ok(aiExpenseService.generateMonthlyInsights(principal.getId(), month));
    }

    @PatchMapping("/insights/{id}/read")
    public ResponseEntity<AiInsightResponse> markRead(
        @AuthenticationPrincipal CustomUserPrincipal principal,
        @PathVariable Long id
    ) {
        return ResponseEntity.ok(aiExpenseService.markInsightRead(principal.getId(), id));
    }

    @PostMapping("/chat")
    public ResponseEntity<AiChatResponse> chat(
        @AuthenticationPrincipal CustomUserPrincipal principal,
        @Valid @RequestBody AiChatRequest request
    ) {
        return ResponseEntity.ok(aiExpenseService.chat(principal.getId(), request));
    }
}
