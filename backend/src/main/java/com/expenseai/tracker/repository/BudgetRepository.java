package com.expenseai.tracker.repository;

import com.expenseai.tracker.entity.Budget;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BudgetRepository extends JpaRepository<Budget, Long> {

    @EntityGraph(attributePaths = {"category"})
    List<Budget> findByUserIdAndMonthYear(Long userId, String monthYear);

    @EntityGraph(attributePaths = {"category"})
    List<Budget> findByUserIdAndMonthYearOrderByCategoryNameAsc(Long userId, String monthYear);

    Optional<Budget> findByUserIdAndCategoryIdAndMonthYear(Long userId, Long categoryId, String monthYear);

    Optional<Budget> findByIdAndUserId(Long id, Long userId);
}
