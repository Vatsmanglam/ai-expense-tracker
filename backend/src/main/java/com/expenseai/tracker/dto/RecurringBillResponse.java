package com.expenseai.tracker.dto;

import com.expenseai.tracker.entity.BillingFrequency;
import com.expenseai.tracker.entity.RecurringBill;
import java.math.BigDecimal;
import java.time.LocalDate;

public record RecurringBillResponse(
    Long id,
    Long categoryId,
    String categoryName,
    String categoryColor,
    String title,
    BigDecimal amount,
    BillingFrequency frequency,
    LocalDate nextDueDate,
    boolean active,
    LocalDate lastProcessedDate
) {
    public static RecurringBillResponse from(RecurringBill bill) {
        return new RecurringBillResponse(
            bill.getId(),
            bill.getCategory().getId(),
            bill.getCategory().getName(),
            bill.getCategory().getColorHex(),
            bill.getTitle(),
            bill.getAmount(),
            bill.getFrequency(),
            bill.getNextDueDate(),
            bill.isActive(),
            bill.getLastProcessedDate()
        );
    }
}
