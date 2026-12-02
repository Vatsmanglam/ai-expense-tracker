package com.expenseai.tracker.dto;

import com.expenseai.tracker.entity.Expense;
import com.expenseai.tracker.entity.ExpenseSource;
import com.expenseai.tracker.entity.PaymentMethod;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record ExpenseResponse(
    Long id,
    Long categoryId,
    String categoryName,
    String categoryColor,
    BigDecimal amount,
    String merchant,
    String description,
    LocalDate expenseDate,
    PaymentMethod paymentMethod,
    ExpenseSource source,
    String rawInput,
    Instant createdAt
) {
    public static ExpenseResponse from(Expense e) {
        return new ExpenseResponse(
            e.getId(),
            e.getCategory().getId(),
            e.getCategory().getName(),
            e.getCategory().getColorHex(),
            e.getAmount(),
            e.getMerchant(),
            e.getDescription(),
            e.getExpenseDate(),
            e.getPaymentMethod(),
            e.getSource(),
            e.getRawInput(),
            e.getCreatedAt()
        );
    }
}
