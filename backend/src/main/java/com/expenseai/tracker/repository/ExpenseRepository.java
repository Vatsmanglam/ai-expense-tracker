package com.expenseai.tracker.repository;

import com.expenseai.tracker.entity.Expense;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ExpenseRepository extends JpaRepository<Expense, Long> {

    @EntityGraph(attributePaths = {"category"})
    Optional<Expense> findByIdAndUserId(Long id, Long userId);

    @EntityGraph(attributePaths = {"category"})
    @Query("""
        SELECT e FROM Expense e
        WHERE e.user.id = :userId
          AND e.expenseDate BETWEEN :startDate AND :endDate
          AND (
              :search = ''
              OR LOWER(COALESCE(e.merchant, '')) LIKE LOWER(CONCAT('%', :search, '%'))
              OR LOWER(COALESCE(e.description, '')) LIKE LOWER(CONCAT('%', :search, '%'))
          )
        ORDER BY e.expenseDate DESC, e.id DESC
        """)
    Page<Expense> searchUserExpenses(
        @Param("userId") Long userId,
        @Param("startDate") LocalDate startDate,
        @Param("endDate") LocalDate endDate,
        @Param("search") String search,
        Pageable pageable
    );

    @EntityGraph(attributePaths = {"category"})
    @Query("""
        SELECT e FROM Expense e
        WHERE e.user.id = :userId
          AND e.expenseDate BETWEEN :startDate AND :endDate
          AND e.category.id = :categoryId
          AND (
              :search = ''
              OR LOWER(COALESCE(e.merchant, '')) LIKE LOWER(CONCAT('%', :search, '%'))
              OR LOWER(COALESCE(e.description, '')) LIKE LOWER(CONCAT('%', :search, '%'))
          )
        ORDER BY e.expenseDate DESC, e.id DESC
        """)
    Page<Expense> searchUserExpensesByCategory(
        @Param("userId") Long userId,
        @Param("startDate") LocalDate startDate,
        @Param("endDate") LocalDate endDate,
        @Param("categoryId") Long categoryId,
        @Param("search") String search,
        Pageable pageable
    );

    @EntityGraph(attributePaths = {"category"})
    List<Expense> findByUserIdAndExpenseDateBetweenOrderByExpenseDateDescIdDesc(
        Long userId,
        LocalDate startDate,
        LocalDate endDate
    );

    @Query("""
        SELECT COALESCE(SUM(e.amount), 0)
        FROM Expense e
        WHERE e.user.id = :userId
          AND e.expenseDate BETWEEN :startDate AND :endDate
        """)
    BigDecimal sumAmountForUserBetween(
        @Param("userId") Long userId,
        @Param("startDate") LocalDate startDate,
        @Param("endDate") LocalDate endDate
    );

    @Query("""
        SELECT COUNT(e.id)
        FROM Expense e
        WHERE e.user.id = :userId
          AND e.expenseDate BETWEEN :startDate AND :endDate
        """)
    long countForUserBetween(
        @Param("userId") Long userId,
        @Param("startDate") LocalDate startDate,
        @Param("endDate") LocalDate endDate
    );

    @Query("""
        SELECT COALESCE(SUM(e.amount), 0)
        FROM Expense e
        WHERE e.user.id = :userId
          AND e.category.id = :categoryId
          AND e.expenseDate BETWEEN :startDate AND :endDate
        """)
    BigDecimal sumAmountForUserAndCategoryBetween(
        @Param("userId") Long userId,
        @Param("categoryId") Long categoryId,
        @Param("startDate") LocalDate startDate,
        @Param("endDate") LocalDate endDate
    );

    @Query("""
        SELECT c.id, c.name, c.colorHex, COALESCE(SUM(e.amount), 0), COUNT(e.id)
        FROM Expense e
        JOIN e.category c
        WHERE e.user.id = :userId
          AND e.expenseDate BETWEEN :startDate AND :endDate
        GROUP BY c.id, c.name, c.colorHex
        ORDER BY SUM(e.amount) DESC
        """)
    List<Object[]> findCategoryBreakdownBetween(
        @Param("userId") Long userId,
        @Param("startDate") LocalDate startDate,
        @Param("endDate") LocalDate endDate
    );

    @Query("""
        SELECT e.expenseDate, COALESCE(SUM(e.amount), 0)
        FROM Expense e
        WHERE e.user.id = :userId
          AND e.expenseDate BETWEEN :startDate AND :endDate
        GROUP BY e.expenseDate
        ORDER BY e.expenseDate ASC
        """)
    List<Object[]> findDailyTotalsBetween(
        @Param("userId") Long userId,
        @Param("startDate") LocalDate startDate,
        @Param("endDate") LocalDate endDate
    );

    @Query("""
        SELECT YEAR(e.expenseDate), MONTH(e.expenseDate), COALESCE(SUM(e.amount), 0)
        FROM Expense e
        WHERE e.user.id = :userId
          AND e.expenseDate BETWEEN :startDate AND :endDate
        GROUP BY YEAR(e.expenseDate), MONTH(e.expenseDate)
        ORDER BY YEAR(e.expenseDate) ASC, MONTH(e.expenseDate) ASC
        """)
    List<Object[]> findMonthlyTotalsBetween(
        @Param("userId") Long userId,
        @Param("startDate") LocalDate startDate,
        @Param("endDate") LocalDate endDate
    );
}
