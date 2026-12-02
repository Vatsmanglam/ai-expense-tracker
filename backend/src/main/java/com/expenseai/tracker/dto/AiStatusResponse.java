package com.expenseai.tracker.dto;

public record AiStatusResponse(
    String provider,
    String model,
    boolean geminiConfigured
) {}
