package com.expenseai.tracker.dto;

import java.math.BigDecimal;

public record BudgetResponse(
    Long id,
    Long categoryId,
    String categoryName,
    String categoryColor,
    String monthYear,
    BigDecimal limitAmount,
    BigDecimal spentAmount,
    BigDecimal remainingAmount,
    double utilizationPct,
    boolean overBudget
) {}
