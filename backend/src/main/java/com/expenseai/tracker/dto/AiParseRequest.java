package com.expenseai.tracker.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AiParseRequest(
    @NotBlank(message = "Expense text is required")
    @Size(max = 500)
    String text,
    Boolean autoSave
) {}
