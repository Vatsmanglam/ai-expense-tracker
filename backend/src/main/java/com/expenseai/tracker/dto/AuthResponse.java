package com.expenseai.tracker.dto;

import com.expenseai.tracker.entity.Role;
import java.math.BigDecimal;

public record AuthResponse(
    String token,
    String tokenType,
    Long userId,
    String fullName,
    String email,
    Role role,
    BigDecimal monthlyIncome
) {
    public static AuthResponse bearer(
        String token,
        Long userId,
        String fullName,
        String email,
        Role role,
        BigDecimal monthlyIncome
    ) {
        return new AuthResponse(token, "Bearer", userId, fullName, email, role, monthlyIncome);
    }
}
