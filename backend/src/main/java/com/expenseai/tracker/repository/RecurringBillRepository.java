package com.expenseai.tracker.repository;

import com.expenseai.tracker.entity.RecurringBill;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecurringBillRepository extends JpaRepository<RecurringBill, Long> {

    @EntityGraph(attributePaths = {"category"})
    List<RecurringBill> findByUserIdOrderByNextDueDateAsc(Long userId);

    @EntityGraph(attributePaths = {"category", "user"})
    List<RecurringBill> findByActiveTrueAndNextDueDateLessThanEqual(LocalDate date);

    @EntityGraph(attributePaths = {"category"})
    Optional<RecurringBill> findByIdAndUserId(Long id, Long userId);
}
