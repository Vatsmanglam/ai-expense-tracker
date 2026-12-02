package com.expenseai.tracker.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;

public record UpdateProfileRequest(
    @NotBlank(message = "Full name is required")
    @Size(max = 100)
    String fullName,

    @DecimalMin(value = "0.00", message = "Monthly income cannot be negative")
    BigDecimal monthlyIncome
) {}
