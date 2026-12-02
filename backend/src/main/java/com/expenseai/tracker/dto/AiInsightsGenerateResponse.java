package com.expenseai.tracker.dto;

import java.util.List;

public record AiInsightsGenerateResponse(
    String month,
    String usedProvider,
    List<AiInsightResponse> insights
) {}
