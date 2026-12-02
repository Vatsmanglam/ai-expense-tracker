package com.expenseai.tracker.controller;

import com.expenseai.tracker.dto.AnalyticsSummaryResponse;
import com.expenseai.tracker.security.CustomUserPrincipal;
import com.expenseai.tracker.service.AnalyticsService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;

    public AnalyticsController(AnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/summary")
    public ResponseEntity<AnalyticsSummaryResponse> summary(
        @AuthenticationPrincipal CustomUserPrincipal principal,
        @RequestParam(required = false) String month
    ) {
        return ResponseEntity.ok(analyticsService.getMonthlySummary(principal.getId(), month));
    }
}
