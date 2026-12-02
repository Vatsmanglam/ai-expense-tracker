package com.expenseai.tracker.dto;

import com.expenseai.tracker.entity.PaymentMethod;
import java.math.BigDecimal;
import java.time.LocalDate;

public record AiParseResponse(
    BigDecimal amount,
    String merchant,
    String description,
    Long categoryId,
    String categoryName,
    LocalDate expenseDate,
    PaymentMethod paymentMethod,
    String usedProvider,
    ExpenseResponse savedExpense
) {}
