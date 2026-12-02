package com.expenseai.tracker.service;

import com.expenseai.tracker.dto.AnalyticsSummaryResponse;
import com.expenseai.tracker.dto.AnalyticsSummaryResponse.CategoryBreakdownItem;
import com.expenseai.tracker.dto.AnalyticsSummaryResponse.DailySpendPoint;
import com.expenseai.tracker.dto.AnalyticsSummaryResponse.MonthlySpendPoint;
import com.expenseai.tracker.entity.User;
import com.expenseai.tracker.exception.BadRequestException;
import com.expenseai.tracker.exception.ResourceNotFoundException;
import com.expenseai.tracker.repository.ExpenseRepository;
import com.expenseai.tracker.repository.UserRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class AnalyticsService {

    private final ExpenseRepository expenseRepository;
    private final UserRepository userRepository;

    public AnalyticsService(ExpenseRepository expenseRepository, UserRepository userRepository) {
        this.expenseRepository = expenseRepository;
        this.userRepository = userRepository;
    }

    public AnalyticsSummaryResponse getMonthlySummary(Long userId, String month) {
        YearMonth targetMonth = parseMonth(month);
        YearMonth previousMonth = targetMonth.minusMonths(1);

        LocalDate start = targetMonth.atDay(1);
        LocalDate end = targetMonth.atEndOfMonth();
        LocalDate prevStart = previousMonth.atDay(1);
        LocalDate prevEnd = previousMonth.atEndOfMonth();

        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        BigDecimal totalSpent = nonNull(expenseRepository.sumAmountForUserBetween(userId, start, end));
        BigDecimal previousSpent = nonNull(expenseRepository.sumAmountForUserBetween(userId, prevStart, prevEnd));
        long txCount = expenseRepository.countForUserBetween(userId, start, end);

        double momChangePct = 0.0;
        if (previousSpent.compareTo(BigDecimal.ZERO) > 0) {
            momChangePct = totalSpent.subtract(previousSpent)
                .multiply(BigDecimal.valueOf(100))
                .divide(previousSpent, 2, RoundingMode.HALF_UP)
                .doubleValue();
        } else if (totalSpent.compareTo(BigDecimal.ZERO) > 0) {
            momChangePct = 100.0;
        }

        int divisorDays = targetMonth.equals(YearMonth.now())
            ? Math.max(LocalDate.now().getDayOfMonth(), 1)
            : targetMonth.lengthOfMonth();
        BigDecimal averageDaily = totalSpent.divide(BigDecimal.valueOf(divisorDays), 2, RoundingMode.HALF_UP);

        BigDecimal monthlyIncome = user.getMonthlyIncome();
        BigDecimal estimatedSavings = monthlyIncome != null
            ? monthlyIncome.subtract(totalSpent)
            : null;

        List<Object[]> breakdownRows = expenseRepository.findCategoryBreakdownBetween(userId, start, end);
        List<CategoryBreakdownItem> categoryBreakdown = new ArrayList<>();
        for (Object[] row : breakdownRows) {
            Long catId = ((Number) row[0]).longValue();
            String catName = (String) row[1];
            String colorHex = (String) row[2];
            BigDecimal amount = nonNull((BigDecimal) row[3]);
            long catCount = ((Number) row[4]).longValue();
            double pct = totalSpent.compareTo(BigDecimal.ZERO) > 0
                ? amount.multiply(BigDecimal.valueOf(100)).divide(totalSpent, 2, RoundingMode.HALF_UP).doubleValue()
                : 0.0;
            categoryBreakdown.add(new CategoryBreakdownItem(catId, catName, colorHex, amount, pct, catCount));
        }

        String topCategory = categoryBreakdown.isEmpty() ? null : categoryBreakdown.get(0).categoryName();

        List<DailySpendPoint> dailyTrend = expenseRepository.findDailyTotalsBetween(userId, start, end)
            .stream()
            .map(row -> new DailySpendPoint((LocalDate) row[0], nonNull((BigDecimal) row[1])))
            .toList();

        YearMonth trendStartMonth = targetMonth.minusMonths(5);
        Map<String, BigDecimal> sixMonthMap = new LinkedHashMap<>();
        for (int i = 0; i < 6; i++) {
            sixMonthMap.put(trendStartMonth.plusMonths(i).toString(), BigDecimal.ZERO);
        }
        for (Object[] row : expenseRepository.findMonthlyTotalsBetween(userId, trendStartMonth.atDay(1), end)) {
            int year = ((Number) row[0]).intValue();
            int m = ((Number) row[1]).intValue();
            YearMonth ym = YearMonth.of(year, m);
            sixMonthMap.put(ym.toString(), nonNull((BigDecimal) row[2]));
        }
        List<MonthlySpendPoint> monthlyTrend = sixMonthMap.entrySet().stream()
            .map(e -> new MonthlySpendPoint(e.getKey(), e.getValue()))
            .toList();

        return new AnalyticsSummaryResponse(
            targetMonth.toString(),
            totalSpent,
            previousSpent,
            momChangePct,
            txCount,
            averageDaily,
            monthlyIncome,
            estimatedSavings,
            topCategory,
            categoryBreakdown,
            dailyTrend,
            monthlyTrend
        );
    }

    public YearMonth parseMonth(String month) {
        if (month == null || month.isBlank()) {
            return YearMonth.now();
        }
        try {
            return YearMonth.parse(month.trim());
        } catch (DateTimeParseException ex) {
            throw new BadRequestException("Invalid month format. Expected YYYY-MM");
        }
    }

    private BigDecimal nonNull(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }
}
