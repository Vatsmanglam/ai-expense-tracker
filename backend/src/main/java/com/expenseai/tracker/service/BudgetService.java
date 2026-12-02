package com.expenseai.tracker.service;

import com.expenseai.tracker.dto.BudgetRequest;
import com.expenseai.tracker.dto.BudgetResponse;
import com.expenseai.tracker.entity.Budget;
import com.expenseai.tracker.entity.Category;
import com.expenseai.tracker.entity.User;
import com.expenseai.tracker.exception.ResourceNotFoundException;
import com.expenseai.tracker.repository.BudgetRepository;
import com.expenseai.tracker.repository.CategoryRepository;
import com.expenseai.tracker.repository.ExpenseRepository;
import com.expenseai.tracker.repository.UserRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BudgetService {

    private final BudgetRepository budgetRepository;
    private final CategoryRepository categoryRepository;
    private final ExpenseRepository expenseRepository;
    private final UserRepository userRepository;
    private final AnalyticsService analyticsService;

    public BudgetService(
        BudgetRepository budgetRepository,
        CategoryRepository categoryRepository,
        ExpenseRepository expenseRepository,
        UserRepository userRepository,
        AnalyticsService analyticsService
    ) {
        this.budgetRepository = budgetRepository;
        this.categoryRepository = categoryRepository;
        this.expenseRepository = expenseRepository;
        this.userRepository = userRepository;
        this.analyticsService = analyticsService;
    }

    public List<BudgetResponse> listForMonth(Long userId, String month) {
        YearMonth ym = analyticsService.parseMonth(month);
        String monthYear = ym.toString();
        LocalDate start = ym.atDay(1);
        LocalDate end = ym.atEndOfMonth();

        return budgetRepository.findByUserIdAndMonthYearOrderByCategoryNameAsc(userId, monthYear)
            .stream()
            .map(b -> toResponse(b, userId, start, end))
            .toList();
    }

    @Transactional
    public BudgetResponse upsert(Long userId, BudgetRequest request) {
        YearMonth ym = analyticsService.parseMonth(request.monthYear());
        String monthYear = ym.toString();
        Category category = categoryRepository.findAccessibleById(request.categoryId(), userId)
            .orElseThrow(() -> new ResourceNotFoundException("Category not found or inaccessible"));

        Budget budget = budgetRepository.findByUserIdAndCategoryIdAndMonthYear(userId, category.getId(), monthYear)
            .orElseGet(() -> {
                Budget created = new Budget();
                User user = userRepository.getReferenceById(userId);
                created.setUser(user);
                created.setCategory(category);
                created.setMonthYear(monthYear);
                return created;
            });

        budget.setLimitAmount(request.limitAmount());
        Budget saved = budgetRepository.save(budget);
        return toResponse(saved, userId, ym.atDay(1), ym.atEndOfMonth());
    }

    @Transactional
    public void delete(Long userId, Long budgetId) {
        Budget budget = budgetRepository.findByIdAndUserId(budgetId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Budget not found"));
        budgetRepository.delete(budget);
    }

    private BudgetResponse toResponse(Budget b, Long userId, LocalDate start, LocalDate end) {
        BigDecimal spent = expenseRepository.sumAmountForUserAndCategoryBetween(
            userId, b.getCategory().getId(), start, end
        );
        if (spent == null) {
            spent = BigDecimal.ZERO;
        }
        BigDecimal limit = b.getLimitAmount();
        BigDecimal remaining = limit.subtract(spent);
        double pct = limit.compareTo(BigDecimal.ZERO) > 0
            ? spent.multiply(BigDecimal.valueOf(100)).divide(limit, 2, RoundingMode.HALF_UP).doubleValue()
            : 0.0;
        return new BudgetResponse(
            b.getId(),
            b.getCategory().getId(),
            b.getCategory().getName(),
            b.getCategory().getColorHex(),
            b.getMonthYear(),
            limit,
            spent,
            remaining,
            pct,
            spent.compareTo(limit) > 0
        );
    }
}
