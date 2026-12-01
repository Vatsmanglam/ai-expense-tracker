package com.expenseai.tracker.dto;

import com.expenseai.tracker.entity.Role;
import java.math.BigDecimal;

public record UserProfileResponse(
    Long id,
    String fullName,
    String email,
    Role role,
    BigDecimal monthlyIncome
) {}
