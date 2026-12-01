package com.expenseai.tracker.repository;

import com.expenseai.tracker.entity.AiInsight;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AiInsightRepository extends JpaRepository<AiInsight, Long> {

    List<AiInsight> findByUserIdOrderByCreatedAtDesc(Long userId);

    List<AiInsight> findByUserIdAndMonthYearOrderByCreatedAtDesc(Long userId, String monthYear);
}
