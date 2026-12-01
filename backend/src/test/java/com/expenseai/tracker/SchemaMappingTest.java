package com.expenseai.tracker;

import static org.assertj.core.api.Assertions.assertThat;

import com.expenseai.tracker.entity.AiInsight;
import com.expenseai.tracker.entity.BillingFrequency;
import com.expenseai.tracker.entity.Budget;
import com.expenseai.tracker.entity.Category;
import com.expenseai.tracker.entity.Expense;
import com.expenseai.tracker.entity.ExpenseSource;
import com.expenseai.tracker.entity.InsightSeverity;
import com.expenseai.tracker.entity.InsightType;
import com.expenseai.tracker.entity.PaymentMethod;
import com.expenseai.tracker.entity.RecurringBill;
import com.expenseai.tracker.entity.Role;
import com.expenseai.tracker.entity.User;
import com.expenseai.tracker.repository.AiInsightRepository;
import com.expenseai.tracker.repository.BudgetRepository;
import com.expenseai.tracker.repository.CategoryRepository;
import com.expenseai.tracker.repository.ExpenseRepository;
import com.expenseai.tracker.repository.RecurringBillRepository;
import com.expenseai.tracker.repository.UserRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SchemaMappingTest {

    @Autowired private UserRepository userRepository;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private ExpenseRepository expenseRepository;
    @Autowired private BudgetRepository budgetRepository;
    @Autowired private RecurringBillRepository recurringBillRepository;
    @Autowired private AiInsightRepository aiInsightRepository;

    @Test
    void seedsDefaultCategoriesAndPersistsAllSixEntities() {
        List<Category> globalCategories = categoryRepository.findAll();
        assertThat(globalCategories).hasSizeGreaterThanOrEqualTo(9);

        User user = userRepository.save(new User("Aarav Sharma", "aarav@example.com", "hashed-pw", Role.USER));
        Category food = categoryRepository.findByNameForUser("Food & Dining", user.getId()).orElseThrow();

        Expense expense = new Expense();
        expense.setUser(user);
        expense.setCategory(food);
        expense.setAmount(new BigDecimal("380.00"));
        expense.setMerchant("Swiggy");
        expense.setDescription("Lunch order");
        expense.setExpenseDate(LocalDate.of(2026, 12, 1));
        expense.setPaymentMethod(PaymentMethod.UPI);
        expense.setSource(ExpenseSource.AI_NATURAL_LANGUAGE);
        expense.setRawInput("Swiggy pe 380 kharch kiye");
        expenseRepository.save(expense);

        Budget budget = new Budget();
        budget.setUser(user);
        budget.setCategory(food);
        budget.setMonthYear("2026-12");
        budget.setLimitAmount(new BigDecimal("5000.00"));
        budgetRepository.save(budget);

        RecurringBill bill = new RecurringBill();
        bill.setUser(user);
        bill.setCategory(food);
        bill.setTitle("Tiffin Plan");
        bill.setAmount(new BigDecimal("2500.00"));
        bill.setFrequency(BillingFrequency.MONTHLY);
        bill.setNextDueDate(LocalDate.of(2026, 12, 5));
        recurringBillRepository.save(bill);

        AiInsight insight = new AiInsight();
        insight.setUser(user);
        insight.setMonthYear("2026-12");
        insight.setInsightType(InsightType.SAVINGS_TIP);
        insight.setTitle("Food delivery spike");
        insight.setMessage("Consider home meals twice a week to save ₹1,200/month.");
        insight.setSeverity(InsightSeverity.INFO);
        aiInsightRepository.save(insight);

        BigDecimal total = expenseRepository.sumAmountForUserBetween(
            user.getId(),
            LocalDate.of(2026, 12, 1),
            LocalDate.of(2026, 12, 31)
        );
        assertThat(total).isEqualByComparingTo("380.00");
        assertThat(expenseRepository.findCategoryBreakdownBetween(
            user.getId(),
            LocalDate.of(2026, 12, 1),
            LocalDate.of(2026, 12, 31)
        )).hasSize(1);
        assertThat(budgetRepository.findByUserIdAndMonthYear(user.getId(), "2026-12")).hasSize(1);
        assertThat(recurringBillRepository.findByUserIdOrderByNextDueDateAsc(user.getId())).hasSize(1);
        assertThat(aiInsightRepository.findByUserIdAndMonthYearOrderByCreatedAtDesc(user.getId(), "2026-12")).hasSize(1);
    }
}
