package com.expenseai.tracker.repository;

import com.expenseai.tracker.entity.RecurringBill;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RecurringBillRepository extends JpaRepository<RecurringBill, Long> {

    List<RecurringBill> findByUserIdOrderByNextDueDateAsc(Long userId);

    List<RecurringBill> findByActiveTrueAndNextDueDateLessThanEqual(LocalDate date);
}
