package com.expenseai.tracker.dto;

public record AiChatResponse(
    String answer,
    String usedProvider,
    String month
) {}
