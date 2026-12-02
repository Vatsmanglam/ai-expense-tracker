package com.expenseai.tracker.dto;

import java.util.List;

public record CsvImportResponse(
    int importedCount,
    int skippedCount,
    List<String> errors,
    List<ExpenseResponse> importedExpenses
) {}
