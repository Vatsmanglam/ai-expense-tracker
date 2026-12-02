package com.expenseai.tracker.service;

import com.expenseai.tracker.dto.CsvImportResponse;
import com.expenseai.tracker.dto.ExpenseRequest;
import com.expenseai.tracker.dto.ExpenseResponse;
import com.expenseai.tracker.dto.PagedResponse;
import com.expenseai.tracker.entity.Category;
import com.expenseai.tracker.entity.Expense;
import com.expenseai.tracker.entity.ExpenseSource;
import com.expenseai.tracker.entity.PaymentMethod;
import com.expenseai.tracker.entity.User;
import com.expenseai.tracker.exception.BadRequestException;
import com.expenseai.tracker.exception.ResourceNotFoundException;
import com.expenseai.tracker.repository.CategoryRepository;
import com.expenseai.tracker.repository.ExpenseRepository;
import com.expenseai.tracker.repository.UserRepository;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ExpenseService {

    private final ExpenseRepository expenseRepository;
    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;
    private final CategoryClassifier categoryClassifier;

    public ExpenseService(
        ExpenseRepository expenseRepository,
        CategoryRepository categoryRepository,
        UserRepository userRepository,
        CategoryClassifier categoryClassifier
    ) {
        this.expenseRepository = expenseRepository;
        this.categoryRepository = categoryRepository;
        this.userRepository = userRepository;
        this.categoryClassifier = categoryClassifier;
    }

    @Transactional
    public ExpenseResponse create(Long userId, ExpenseRequest request, ExpenseSource source, String rawInput) {
        Category category = categoryRepository.findAccessibleById(request.categoryId(), userId)
            .orElseThrow(() -> new ResourceNotFoundException("Category not found or inaccessible"));
        User user = userRepository.getReferenceById(userId);

        Expense expense = new Expense();
        expense.setUser(user);
        expense.setCategory(category);
        expense.setAmount(request.amount());
        expense.setMerchant(trimOrNull(request.merchant()));
        expense.setDescription(trimOrNull(request.description()));
        expense.setExpenseDate(request.expenseDate());
        expense.setPaymentMethod(request.paymentMethod() != null ? request.paymentMethod() : PaymentMethod.UPI);
        expense.setSource(source != null ? source : ExpenseSource.MANUAL);
        expense.setRawInput(trimOrNull(rawInput));

        return ExpenseResponse.from(expenseRepository.save(expense));
    }

    public PagedResponse<ExpenseResponse> list(
        Long userId,
        String month,
        LocalDate startDate,
        LocalDate endDate,
        Long categoryId,
        String search,
        int page,
        int size
    ) {
        LocalDate[] range = resolveDateRange(month, startDate, endDate);
        String cleanSearch = trimOrNull(search);
        String safeSearch = cleanSearch != null ? cleanSearch : "";
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        Page<Expense> result = (categoryId != null)
            ? expenseRepository.searchUserExpensesByCategory(userId, range[0], range[1], categoryId, safeSearch, pageable)
            : expenseRepository.searchUserExpenses(userId, range[0], range[1], safeSearch, pageable);
        return new PagedResponse<>(
            result.getContent().stream().map(ExpenseResponse::from).toList(),
            result.getNumber(),
            result.getSize(),
            result.getTotalElements(),
            result.getTotalPages()
        );
    }

    public ExpenseResponse getById(Long userId, Long expenseId) {
        Expense expense = expenseRepository.findByIdAndUserId(expenseId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Expense not found"));
        return ExpenseResponse.from(expense);
    }

    @Transactional
    public ExpenseResponse update(Long userId, Long expenseId, ExpenseRequest request) {
        Expense expense = expenseRepository.findByIdAndUserId(expenseId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Expense not found"));
        Category category = categoryRepository.findAccessibleById(request.categoryId(), userId)
            .orElseThrow(() -> new ResourceNotFoundException("Category not found or inaccessible"));

        expense.setCategory(category);
        expense.setAmount(request.amount());
        expense.setMerchant(trimOrNull(request.merchant()));
        expense.setDescription(trimOrNull(request.description()));
        expense.setExpenseDate(request.expenseDate());
        if (request.paymentMethod() != null) {
            expense.setPaymentMethod(request.paymentMethod());
        }
        return ExpenseResponse.from(expenseRepository.save(expense));
    }

    @Transactional
    public void delete(Long userId, Long expenseId) {
        Expense expense = expenseRepository.findByIdAndUserId(expenseId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Expense not found"));
        expenseRepository.delete(expense);
    }

    /**
     * Imports CSV rows of format: date(YYYY-MM-DD),merchant,amount,description[,category][,paymentMethod]
     */
    @Transactional
    public CsvImportResponse importCsv(Long userId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("CSV file is empty");
        }
        List<Category> available = categoryRepository.findAllAvailableForUser(userId);
        User user = userRepository.getReferenceById(userId);
        List<ExpenseResponse> imported = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        int skipped = 0;

        try (BufferedReader reader = new BufferedReader(
            new InputStreamReader(file.getInputStream(), StandardCharsets.UTF_8)
        )) {
            String line;
            int lineNum = 0;
            while ((line = reader.readLine()) != null) {
                lineNum++;
                String trimmed = line.trim();
                if (trimmed.isEmpty()) {
                    continue;
                }
                if (lineNum == 1 && trimmed.toLowerCase().startsWith("date")) {
                    continue;
                }
                String[] parts = trimmed.split(",", -1);
                if (parts.length < 3) {
                    skipped++;
                    errors.add("Line " + lineNum + ": expected at least date,merchant,amount");
                    continue;
                }
                try {
                    LocalDate date = LocalDate.parse(parts[0].trim());
                    String merchant = parts[1].trim();
                    BigDecimal amount = new BigDecimal(parts[2].trim());
                    if (amount.compareTo(BigDecimal.ZERO) <= 0) {
                        throw new IllegalArgumentException("Amount must be positive");
                    }
                    String description = parts.length > 3 ? parts[3].trim() : "";
                    String explicitCategory = parts.length > 4 ? parts[4].trim() : "";
                    String categoryHint = !explicitCategory.isBlank()
                        ? explicitCategory
                        : categoryClassifier.suggestCategoryName(merchant + " " + description);
                    Category category = categoryClassifier.matchCategory(categoryHint, available);

                    PaymentMethod method = PaymentMethod.UPI;
                    if (parts.length > 5 && !parts[5].isBlank()) {
                        method = PaymentMethod.valueOf(parts[5].trim().toUpperCase());
                    }

                    Expense e = new Expense();
                    e.setUser(user);
                    e.setCategory(category);
                    e.setAmount(amount);
                    e.setMerchant(trimOrNull(merchant));
                    e.setDescription(trimOrNull(description));
                    e.setExpenseDate(date);
                    e.setPaymentMethod(method);
                    e.setSource(ExpenseSource.CSV_IMPORT);
                    e.setRawInput(trimmed.length() > 500 ? trimmed.substring(0, 500) : trimmed);
                    imported.add(ExpenseResponse.from(expenseRepository.save(e)));
                } catch (Exception ex) {
                    skipped++;
                    errors.add("Line " + lineNum + ": " + ex.getMessage());
                }
            }
        } catch (IOException ex) {
            throw new BadRequestException("Failed to read CSV file: " + ex.getMessage());
        }

        return new CsvImportResponse(imported.size(), skipped, errors, imported);
    }

    private LocalDate[] resolveDateRange(String month, LocalDate startDate, LocalDate endDate) {
        if (startDate != null && endDate != null) {
            if (startDate.isAfter(endDate)) {
                throw new BadRequestException("startDate cannot be after endDate");
            }
            return new LocalDate[] {startDate, endDate};
        }
        YearMonth ym = (month != null && !month.isBlank()) ? YearMonth.parse(month.trim()) : YearMonth.now();
        return new LocalDate[] {ym.atDay(1), ym.atEndOfMonth()};
    }

    private String trimOrNull(String value) {
        if (value == null) {
            return null;
        }
        String t = value.trim();
        return t.isEmpty() ? null : t;
    }
}
