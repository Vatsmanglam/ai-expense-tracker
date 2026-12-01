package com.expenseai.tracker.entity;

/**
 * Tracks how an expense record was created for auditability and analytics.
 */
public enum ExpenseSource {
    MANUAL,
    AI_NATURAL_LANGUAGE,
    CSV_IMPORT,
    RECURRING
}
