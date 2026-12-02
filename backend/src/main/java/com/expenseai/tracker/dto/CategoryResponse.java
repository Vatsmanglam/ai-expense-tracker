package com.expenseai.tracker.dto;

public record CategoryResponse(
    Long id,
    String name,
    String icon,
    String colorHex,
    boolean custom
) {}
