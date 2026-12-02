package com.expenseai.tracker.service;

import com.expenseai.tracker.dto.AiChatRequest;
import com.expenseai.tracker.dto.AiChatResponse;
import com.expenseai.tracker.dto.AiInsightResponse;
import com.expenseai.tracker.dto.AiInsightsGenerateResponse;
import com.expenseai.tracker.dto.AiParseRequest;
import com.expenseai.tracker.dto.AiParseResponse;
import com.expenseai.tracker.dto.AiStatusResponse;
import com.expenseai.tracker.dto.AnalyticsSummaryResponse;
import com.expenseai.tracker.dto.BudgetResponse;
import com.expenseai.tracker.dto.ExpenseRequest;
import com.expenseai.tracker.dto.ExpenseResponse;
import com.expenseai.tracker.dto.RecurringBillResponse;
import com.expenseai.tracker.entity.AiInsight;
import com.expenseai.tracker.entity.Category;
import com.expenseai.tracker.entity.Expense;
import com.expenseai.tracker.entity.ExpenseSource;
import com.expenseai.tracker.entity.InsightSeverity;
import com.expenseai.tracker.entity.InsightType;
import com.expenseai.tracker.entity.PaymentMethod;
import com.expenseai.tracker.entity.User;
import com.expenseai.tracker.exception.BadRequestException;
import com.expenseai.tracker.exception.ResourceNotFoundException;
import com.expenseai.tracker.repository.AiInsightRepository;
import com.expenseai.tracker.repository.CategoryRepository;
import com.expenseai.tracker.repository.ExpenseRepository;
import com.expenseai.tracker.repository.UserRepository;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
public class AiExpenseService {

    private static final Pattern AMOUNT_PATTERN = Pattern.compile("(?:rs\\.?|inr|\\u20B9)?\\s*(\\d+(?:\\.\\d{1,2})?)", Pattern.CASE_INSENSITIVE);
    private static final List<String> SUPPORTED_IMAGE_TYPES = List.of("image/png", "image/jpeg", "image/jpg", "image/webp");

    private final GeminiClient geminiClient;
    private final ObjectMapper objectMapper;
    private final CategoryRepository categoryRepository;
    private final CategoryClassifier categoryClassifier;
    private final ExpenseService expenseService;
    private final ExpenseRepository expenseRepository;
    private final AnalyticsService analyticsService;
    private final BudgetService budgetService;
    private final RecurringBillService billService;
    private final AiInsightRepository insightRepository;
    private final UserRepository userRepository;

    public AiExpenseService(
        GeminiClient geminiClient,
        ObjectMapper objectMapper,
        CategoryRepository categoryRepository,
        CategoryClassifier categoryClassifier,
        ExpenseService expenseService,
        ExpenseRepository expenseRepository,
        AnalyticsService analyticsService,
        BudgetService budgetService,
        RecurringBillService billService,
        AiInsightRepository insightRepository,
        UserRepository userRepository
    ) {
        this.geminiClient = geminiClient;
        this.objectMapper = objectMapper;
        this.categoryRepository = categoryRepository;
        this.categoryClassifier = categoryClassifier;
        this.expenseService = expenseService;
        this.expenseRepository = expenseRepository;
        this.analyticsService = analyticsService;
        this.budgetService = budgetService;
        this.billService = billService;
        this.insightRepository = insightRepository;
        this.userRepository = userRepository;
    }

    public AiStatusResponse getStatus() {
        return new AiStatusResponse(
            geminiClient.getProviderName(),
            geminiClient.getModel(),
            geminiClient.isConfigured()
        );
    }

    @Transactional
    public AiParseResponse parseNaturalLanguage(Long userId, AiParseRequest request) {
        List<Category> available = categoryRepository.findAllAvailableForUser(userId);
        String categoryNames = String.join(", ", available.stream().map(Category::getName).toList());

        String systemPrompt = """
            You are a precise financial expense parser. Extract structured expense fields from user text.
            Respond ONLY with valid JSON with keys:
            amount (number), merchant (string), description (string), categoryName (one of: %s),
            expenseDate (YYYY-MM-DD, today is %s), paymentMethod (one of: UPI, CARD, CASH, NET_BANKING, OTHER).
            """.formatted(categoryNames, LocalDate.now());

        Optional<String> aiJson = geminiClient.generateText(systemPrompt, request.text(), true);
        if (aiJson.isPresent()) {
            try {
                JsonNode node = objectMapper.readTree(aiJson.get());
                return buildParsedResponse(
                    userId, node, available, Boolean.TRUE.equals(request.autoSave()), request.text(), "gemini"
                );
            } catch (Exception ignored) {
                // Fall back to deterministic parser if Gemini output cannot be parsed.
            }
        }

        return fallbackParse(userId, request.text(), available, Boolean.TRUE.equals(request.autoSave()));
    }

    @Transactional
    public AiParseResponse scanReceipt(Long userId, MultipartFile image, boolean autoSave) {
        if (image == null || image.isEmpty()) {
            throw new BadRequestException("Receipt image is required");
        }
        String contentType = image.getContentType() != null ? image.getContentType().toLowerCase(Locale.ROOT) : "";
        if (!SUPPORTED_IMAGE_TYPES.contains(contentType)) {
            throw new BadRequestException("Unsupported image type. Please upload PNG, JPEG, or WEBP");
        }
        if (!geminiClient.isConfigured()) {
            throw new BadRequestException(
                "Gemini API key is required for receipt scanning. Add GEMINI_API_KEY in application-local.yml."
            );
        }

        List<Category> available = categoryRepository.findAllAvailableForUser(userId);
        String categoryNames = String.join(", ", available.stream().map(Category::getName).toList());
        String systemPrompt = """
            You are an OCR receipt parser. Read the receipt image and extract the total purchase expense.
            Respond ONLY with valid JSON with keys:
            amount (number), merchant (string), description (short item summary string),
            categoryName (one of: %s), expenseDate (YYYY-MM-DD, default %s if unclear),
            paymentMethod (one of: UPI, CARD, CASH, NET_BANKING, OTHER).
            """.formatted(categoryNames, LocalDate.now());

        try {
            String rawJson = geminiClient.generateWithImage(
                systemPrompt,
                "Extract the expense details from this receipt image.",
                image.getBytes(),
                contentType,
                true
            ).orElseThrow(() -> new BadRequestException("Gemini could not extract receipt details. Please try a clearer image."));

            JsonNode node = objectMapper.readTree(rawJson);
            return buildParsedResponse(
                userId, node, available, autoSave, "Receipt: " + image.getOriginalFilename(), "gemini"
            );
        } catch (IOException ex) {
            throw new BadRequestException("Failed to read uploaded image: " + ex.getMessage());
        }
    }

    public List<AiInsightResponse> listInsights(Long userId, String month) {
        List<AiInsight> list = (month != null && !month.isBlank())
            ? insightRepository.findByUserIdAndMonthYearOrderByCreatedAtDesc(userId, analyticsService.parseMonth(month).toString())
            : insightRepository.findByUserIdOrderByCreatedAtDesc(userId);
        return list.stream().map(AiInsightResponse::from).toList();
    }

    @Transactional
    public AiInsightsGenerateResponse generateMonthlyInsights(Long userId, String month) {
        YearMonth ym = analyticsService.parseMonth(month);
        String monthStr = ym.toString();
        AnalyticsSummaryResponse summary = analyticsService.getMonthlySummary(userId, monthStr);
        List<BudgetResponse> budgets = budgetService.listForMonth(userId, monthStr);
        User user = userRepository.getReferenceById(userId);

        String context = buildFinancialContext(summary, budgets, List.of(), List.of());
        String systemPrompt = """
            You are a personal finance advisor. Based on the user's monthly spending snapshot, generate 3 concise,
            actionable insights. Respond ONLY with a JSON array of objects, each having:
            insightType (one of: ANOMALY, SAVINGS_TIP, MONTHLY_SUMMARY),
            title (short string under 120 chars),
            message (clear 1-2 sentence insight with exact rupee numbers),
            severity (one of: INFO, WARNING, CRITICAL).
            """;

        List<AiInsight> created = new ArrayList<>();
        String usedProvider = "fallback";

        Optional<String> aiJson = geminiClient.generateText(systemPrompt, context, true);
        if (aiJson.isPresent()) {
            try {
                JsonNode arr = objectMapper.readTree(aiJson.get());
                if (arr.isArray() && !arr.isEmpty()) {
                    for (JsonNode item : arr) {
                        created.add(buildInsightEntity(
                            user,
                            monthStr,
                            parseEnum(item.path("insightType").asText("MONTHLY_SUMMARY"), InsightType.class, InsightType.MONTHLY_SUMMARY),
                            truncate(item.path("title").asText("Monthly Financial Insight"), 150),
                            item.path("message").asText("Review your monthly spending breakdown."),
                            parseEnum(item.path("severity").asText("INFO"), InsightSeverity.class, InsightSeverity.INFO)
                        ));
                    }
                    usedProvider = "gemini";
                }
            } catch (Exception ignored) {
                created.clear();
            }
        }

        if (created.isEmpty()) {
            created.addAll(generateFallbackInsights(user, monthStr, summary, budgets));
        }

        List<AiInsightResponse> saved = insightRepository.saveAll(created)
            .stream()
            .map(AiInsightResponse::from)
            .toList();
        return new AiInsightsGenerateResponse(monthStr, usedProvider, saved);
    }

    @Transactional
    public AiInsightResponse markInsightRead(Long userId, Long insightId) {
        AiInsight insight = insightRepository.findByIdAndUserId(insightId, userId)
            .orElseThrow(() -> new ResourceNotFoundException("Insight not found"));
        insight.setRead(true);
        return AiInsightResponse.from(insightRepository.save(insight));
    }

    public AiChatResponse chat(Long userId, AiChatRequest request) {
        YearMonth ym = analyticsService.parseMonth(request.month());
        String monthStr = ym.toString();
        AnalyticsSummaryResponse summary = analyticsService.getMonthlySummary(userId, monthStr);
        List<BudgetResponse> budgets = budgetService.listForMonth(userId, monthStr);
        List<RecurringBillResponse> bills = billService.listForUser(userId);
        List<Expense> recent = expenseRepository.findByUserIdAndExpenseDateBetweenOrderByExpenseDateDescIdDesc(
            userId, ym.atDay(1), ym.atEndOfMonth()
        ).stream().limit(15).toList();

        String context = buildFinancialContext(summary, budgets, bills, recent);
        String systemPrompt = """
            You are FinWise AI, a helpful personal finance assistant embedded in an expense tracker.
            Use INR (₹) for currency. Ground every number strictly in the provided financial context.
            Be concise, practical, and friendly (reply in the user's language, English or Hinglish).
            """;
        String userPrompt = "Financial Context:\n" + context + "\n\nUser Question: " + request.question();

        Optional<String> aiReply = geminiClient.generateText(systemPrompt, userPrompt, false);
        if (aiReply.isPresent()) {
            return new AiChatResponse(aiReply.get(), "gemini", monthStr);
        }
        return new AiChatResponse(buildFallbackChatReply(summary, budgets, bills), "fallback", monthStr);
    }

    private AiParseResponse buildParsedResponse(
        Long userId,
        JsonNode node,
        List<Category> available,
        boolean autoSave,
        String rawInput,
        String provider
    ) {
        BigDecimal amount = node.path("amount").isNumber()
            ? node.path("amount").decimalValue()
            : parseDecimalSafe(node.path("amount").asText("0"));
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Could not detect a valid positive expense amount");
        }
        String merchant = cleanOrDefault(node.path("merchant").asText(""), "General Expense");
        String description = cleanOrDefault(node.path("description").asText(""), rawInput);
        String categoryHint = node.path("categoryName").asText("");
        Category category = categoryClassifier.matchCategory(
            !categoryHint.isBlank() ? categoryHint : categoryClassifier.suggestCategoryName(merchant + " " + description),
            available
        );
        LocalDate date = parseDateSafe(node.path("expenseDate").asText(""));
        PaymentMethod method = parseEnum(node.path("paymentMethod").asText("UPI"), PaymentMethod.class, PaymentMethod.UPI);

        ExpenseResponse saved = autoSave
            ? expenseService.create(
                userId,
                new ExpenseRequest(category.getId(), amount, merchant, description, date, method),
                ExpenseSource.AI_NATURAL_LANGUAGE,
                rawInput
            )
            : null;

        return new AiParseResponse(
            amount,
            merchant,
            description,
            category.getId(),
            category.getName(),
            date,
            method,
            provider,
            saved
        );
    }

    private AiParseResponse fallbackParse(Long userId, String text, List<Category> available, boolean autoSave) {
        Matcher matcher = AMOUNT_PATTERN.matcher(text);
        BigDecimal amount = BigDecimal.ZERO;
        if (matcher.find()) {
            amount = parseDecimalSafe(matcher.group(1));
        }
        if (amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Could not find an amount in your text (e.g. 'Swiggy 450 via UPI')");
        }

        String lower = text.toLowerCase(Locale.ROOT);
        LocalDate date = lower.contains("yesterday") || lower.contains("kal")
            ? LocalDate.now().minusDays(1)
            : LocalDate.now();

        PaymentMethod method = PaymentMethod.UPI;
        if (lower.contains("card") || lower.contains("credit") || lower.contains("debit")) {
            method = PaymentMethod.CARD;
        } else if (lower.contains("cash")) {
            method = PaymentMethod.CASH;
        } else if (lower.contains("netbanking") || lower.contains("neft") || lower.contains("imps")) {
            method = PaymentMethod.NET_BANKING;
        }

        String suggestedCategory = categoryClassifier.suggestCategoryName(text);
        Category category = categoryClassifier.matchCategory(suggestedCategory, available);
        String merchant = extractMerchantFallback(text);

        ExpenseResponse saved = autoSave
            ? expenseService.create(
                userId,
                new ExpenseRequest(category.getId(), amount, merchant, truncate(text.trim(), 255), date, method),
                ExpenseSource.AI_NATURAL_LANGUAGE,
                text
            )
            : null;

        return new AiParseResponse(
            amount,
            merchant,
            truncate(text.trim(), 255),
            category.getId(),
            category.getName(),
            date,
            method,
            "fallback",
            saved
        );
    }

    private List<AiInsight> generateFallbackInsights(
        User user,
        String month,
        AnalyticsSummaryResponse summary,
        List<BudgetResponse> budgets
    ) {
        List<AiInsight> list = new ArrayList<>();
        if (summary.transactionCount() == 0) {
            list.add(buildInsightEntity(
                user,
                month,
                InsightType.MONTHLY_SUMMARY,
                "Start tracking " + month + " expenses",
                "No expenses recorded for " + month + " yet. Add an expense or import a CSV to unlock insights.",
                InsightSeverity.INFO
            ));
            return list;
        }

        String topCat = summary.topCategory() != null ? summary.topCategory() : "General";
        list.add(buildInsightEntity(
            user,
            month,
            InsightType.MONTHLY_SUMMARY,
            "Monthly spend: INR " + summary.totalSpent(),
            "You spent INR " + summary.totalSpent() + " across " + summary.transactionCount()
                + " transactions in " + month + ". Highest spend category: " + topCat + ".",
            InsightSeverity.INFO
        ));

        if (summary.monthOverMonthChangePct() > 20.0) {
            list.add(buildInsightEntity(
                user,
                month,
                InsightType.ANOMALY,
                "Spending jumped " + summary.monthOverMonthChangePct() + "% vs last month",
                "Your spending rose from INR " + summary.previousMonthSpent() + " last month to INR "
                    + summary.totalSpent() + ". Review discretionary purchases in " + topCat + ".",
                InsightSeverity.WARNING
            ));
        }

        for (BudgetResponse b : budgets) {
            if (b.overBudget()) {
                list.add(buildInsightEntity(
                    user,
                    month,
                    InsightType.ANOMALY,
                    b.categoryName() + " exceeded budget (" + b.utilizationPct() + "%)",
                    "Spent INR " + b.spentAmount() + " against a budget of INR " + b.limitAmount() + ".",
                    InsightSeverity.CRITICAL
                ));
            }
        }

        if (summary.monthlyIncome() != null && summary.monthlyIncome().compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal savingsRate = summary.estimatedSavings()
                .multiply(BigDecimal.valueOf(100))
                .divide(summary.monthlyIncome(), 1, RoundingMode.HALF_UP);
            list.add(buildInsightEntity(
                user,
                month,
                InsightType.SAVINGS_TIP,
                "Estimated savings rate: " + savingsRate + "%",
                "With monthly income INR " + summary.monthlyIncome() + ", your projected savings for "
                    + month + " is INR " + summary.estimatedSavings() + ".",
                savingsRate.compareTo(BigDecimal.valueOf(20)) < 0 ? InsightSeverity.WARNING : InsightSeverity.INFO
            ));
        }
        return list;
    }

    private String buildFinancialContext(
        AnalyticsSummaryResponse summary,
        List<BudgetResponse> budgets,
        List<RecurringBillResponse> bills,
        List<Expense> recent
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append("Month: ").append(summary.month())
          .append(" | Total Spent: ").append(summary.totalSpent())
          .append(" | Prev Month: ").append(summary.previousMonthSpent())
          .append(" | MoM Change %: ").append(summary.monthOverMonthChangePct())
          .append(" | Tx Count: ").append(summary.transactionCount())
          .append(" | Income: ").append(summary.monthlyIncome())
          .append(" | Est Savings: ").append(summary.estimatedSavings()).append("\n");

        if (!summary.categoryBreakdown().isEmpty()) {
            sb.append("Categories:\n");
            for (var c : summary.categoryBreakdown()) {
                sb.append("- ").append(c.categoryName()).append(": ").append(c.amount())
                  .append(" (").append(c.percentage()).append("%)\n");
            }
        }
        if (!budgets.isEmpty()) {
            sb.append("Budgets:\n");
            for (BudgetResponse b : budgets) {
                sb.append("- ").append(b.categoryName()).append(": spent ").append(b.spentAmount())
                  .append(" / limit ").append(b.limitAmount()).append(" (").append(b.utilizationPct()).append("%)\n");
            }
        }
        if (!bills.isEmpty()) {
            sb.append("Recurring Bills:\n");
            for (RecurringBillResponse bill : bills) {
                sb.append("- ").append(bill.title()).append(": ").append(bill.amount())
                  .append(" (").append(bill.frequency()).append(", next: ").append(bill.nextDueDate()).append(")\n");
            }
        }
        if (!recent.isEmpty()) {
            sb.append("Recent Expenses:\n");
            for (Expense e : recent) {
                sb.append("- ").append(e.getExpenseDate()).append(" | ")
                  .append(e.getMerchant() != null ? e.getMerchant() : "Expense").append(" | ")
                  .append(e.getCategory().getName()).append(" | ").append(e.getAmount()).append("\n");
            }
        }
        return sb.toString();
    }

    private String buildFallbackChatReply(
        AnalyticsSummaryResponse summary,
        List<BudgetResponse> budgets,
        List<RecurringBillResponse> bills
    ) {
        StringBuilder sb = new StringBuilder();
        sb.append("Smart Summary for ").append(summary.month()).append(":\n");
        sb.append("- Total spent: INR ").append(summary.totalSpent())
          .append(" across ").append(summary.transactionCount()).append(" transactions.\n");
        if (summary.topCategory() != null) {
            sb.append("- Top spending category: ").append(summary.topCategory()).append(".\n");
        }
        if (summary.estimatedSavings() != null) {
            sb.append("- Estimated savings: INR ").append(summary.estimatedSavings()).append(".\n");
        }
        long overCount = budgets.stream().filter(BudgetResponse::overBudget).count();
        if (overCount > 0) {
            sb.append("- Alert: ").append(overCount).append(" category budget(s) exceeded.\n");
        }
        if (!bills.isEmpty()) {
            sb.append("- Active recurring bills tracked: ").append(bills.stream().filter(RecurringBillResponse::active).count()).append(".\n");
        }
        sb.append("\n(Tip: Add GEMINI_API_KEY in application-local.yml to enable full conversational Gemini 2.5 Flash replies!)");
        return sb.toString();
    }

    private AiInsight buildInsightEntity(
        User user,
        String month,
        InsightType type,
        String title,
        String message,
        InsightSeverity severity
    ) {
        AiInsight insight = new AiInsight();
        insight.setUser(user);
        insight.setMonthYear(month);
        insight.setInsightType(type);
        insight.setTitle(title);
        insight.setMessage(message);
        insight.setSeverity(severity);
        return insight;
    }

    private String extractMerchantFallback(String text) {
        String cleaned = text.replaceAll("(?i)\\b(rs\\.?|inr|paid|via|upi|card|cash|today|yesterday|for|on|at|se|pe|me)\\b", " ")
            .replaceAll("\\d+(?:\\.\\d{1,2})?", " ")
            .replaceAll("\\s+", " ")
            .trim();
        if (cleaned.isEmpty()) {
            return "Quick Expense";
        }
        String[] words = cleaned.split(" ");
        return truncate(words.length > 2 ? words[0] + " " + words[1] : cleaned, 120);
    }

    private BigDecimal parseDecimalSafe(String raw) {
        try {
            return new BigDecimal(raw.replaceAll("[^0-9.]", ""));
        } catch (Exception ex) {
            return BigDecimal.ZERO;
        }
    }

    private LocalDate parseDateSafe(String raw) {
        try {
            return (raw != null && !raw.isBlank()) ? LocalDate.parse(raw.trim()) : LocalDate.now();
        } catch (Exception ex) {
            return LocalDate.now();
        }
    }

    private <E extends Enum<E>> E parseEnum(String raw, Class<E> type, E fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return Enum.valueOf(type, raw.trim().toUpperCase(Locale.ROOT).replace(' ', '_'));
        } catch (IllegalArgumentException ex) {
            return fallback;
        }
    }

    private String cleanOrDefault(String value, String fallback) {
        if (value == null || value.isBlank()) {
            return truncate(fallback, 120);
        }
        return truncate(value.trim(), 120);
    }

    private String truncate(String s, int max) {
        if (s == null) {
            return null;
        }
        return s.length() <= max ? s : s.substring(0, max);
    }
}
