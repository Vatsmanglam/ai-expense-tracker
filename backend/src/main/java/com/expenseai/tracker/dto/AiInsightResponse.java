package com.expenseai.tracker.dto;

import com.expenseai.tracker.entity.AiInsight;
import com.expenseai.tracker.entity.InsightSeverity;
import com.expenseai.tracker.entity.InsightType;
import java.time.Instant;

public record AiInsightResponse(
    Long id,
    String monthYear,
    InsightType insightType,
    String title,
    String message,
    InsightSeverity severity,
    boolean read,
    Instant createdAt
) {
    public static AiInsightResponse from(AiInsight insight) {
        return new AiInsightResponse(
            insight.getId(),
            insight.getMonthYear(),
            insight.getInsightType(),
            insight.getTitle(),
            insight.getMessage(),
            insight.getSeverity(),
            insight.isRead(),
            insight.getCreatedAt()
        );
    }
}
