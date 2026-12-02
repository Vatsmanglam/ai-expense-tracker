package com.expenseai.tracker.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record AnalyticsSummaryResponse(
    String month,
    BigDecimal totalSpent,
    BigDecimal previousMonthSpent,
    double monthOverMonthChangePct,
    long transactionCount,
    BigDecimal averageDailySpend,
    BigDecimal monthlyIncome,
    BigDecimal estimatedSavings,
    String topCategory,
    List<CategoryBreakdownItem> categoryBreakdown,
    List<DailySpendPoint> dailyTrend,
    List<MonthlySpendPoint> monthlyTrend
) {
    public record CategoryBreakdownItem(
        Long categoryId,
        String categoryName,
        String colorHex,
        BigDecimal amount,
        double percentage,
        long transactionCount
    ) {}

    public record DailySpendPoint(
        LocalDate date,
        BigDecimal amount
    ) {}

    public record MonthlySpendPoint(
        String month,
        BigDecimal amount
    ) {}
}
