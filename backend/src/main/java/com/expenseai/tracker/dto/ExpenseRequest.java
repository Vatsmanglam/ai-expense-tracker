package com.expenseai.tracker.dto;

import com.expenseai.tracker.entity.PaymentMethod;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record ExpenseRequest(
    @NotNull(message = "Category is required")
    Long categoryId,

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.01", message = "Amount must be greater than 0")
    BigDecimal amount,

    @Size(max = 120)
    String merchant,

    @Size(max = 255)
    String description,

    @NotNull(message = "Expense date is required")
    LocalDate expenseDate,

    PaymentMethod paymentMethod
) {}
