package com.expenseai.tracker.dto;

import com.expenseai.tracker.entity.BillingFrequency;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record RecurringBillRequest(
    @NotNull(message = "Category is required")
    Long categoryId,

    @NotBlank(message = "Title is required")
    @Size(max = 120)
    String title,

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.01", message = "Amount must be greater than 0")
    BigDecimal amount,

    @NotNull(message = "Frequency is required")
    BillingFrequency frequency,

    @NotNull(message = "Next due date is required")
    LocalDate nextDueDate,

    Boolean active
) {}
