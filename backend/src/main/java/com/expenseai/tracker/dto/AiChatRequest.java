package com.expenseai.tracker.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AiChatRequest(
    @NotBlank(message = "Question is required")
    @Size(max = 1000)
    String question,
    String month
) {}
