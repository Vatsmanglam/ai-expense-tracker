package com.expenseai.tracker.service;

import com.expenseai.tracker.entity.Category;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Component;

/**
 * Deterministic keyword classifier used by CSV import and fallback AI parsing.
 */
@Component
public class CategoryClassifier {

    private static final Map<String, List<String>> KEYWORD_MAP = new LinkedHashMap<>();

    static {
        KEYWORD_MAP.put("Food & Dining", List.of(
            "swiggy", "zomato", "blinkit", "zepto", "instamart", "food", "lunch", "dinner",
            "breakfast", "chai", "coffee", "cafe", "starbucks", "dominos", "pizza", "restaurant",
            "biryani", "khana", "snacks", "grocery", "groceries", "bigbasket", "dmart"
        ));
        KEYWORD_MAP.put("Transport", List.of(
            "uber", "ola", "rapido", "metro", "bus", "train", "irctc", "flight", "petrol",
            "diesel", "fuel", "cab", "auto", "parking", "toll", "fastag"
        ));
        KEYWORD_MAP.put("Shopping", List.of(
            "amazon", "flipkart", "myntra", "ajio", "meesho", "nykaa", "clothes", "shoes",
            "mall", "electronics", "gadget", "shopping"
        ));
        KEYWORD_MAP.put("Bills & Utilities", List.of(
            "electricity", "bijli", "water", "gas", "cylinder", "wifi", "broadband", "jio",
            "airtel", "vi", "recharge", "mobile", "postpaid", "dth", "bill", "internet"
        ));
        KEYWORD_MAP.put("Rent & Housing", List.of(
            "rent", "kiraya", "maintenance", "pg", "hostel", "deposit", "society", "maid", "cook"
        ));
        KEYWORD_MAP.put("Health", List.of(
            "pharmacy", "medical", "medicine", "doctor", "hospital", "clinic", "apollo",
            "pharmeasy", "1mg", "gym", "fitness", "health", "lab"
        ));
        KEYWORD_MAP.put("Entertainment", List.of(
            "netflix", "prime", "hotstar", "spotify", "youtube", "movie", "pvr", "inox",
            "bookmyshow", "game", "steam", "concert"
        ));
        KEYWORD_MAP.put("Education", List.of(
            "udemy", "coursera", "book", "books", "course", "tuition", "fees", "exam",
            "stationery", "college", "certification"
        ));
    }

    public String suggestCategoryName(String text) {
        if (text == null || text.isBlank()) {
            return "Other";
        }
        String normalized = text.toLowerCase(Locale.ROOT);
        for (Map.Entry<String, List<String>> entry : KEYWORD_MAP.entrySet()) {
            for (String kw : entry.getValue()) {
                if (normalized.contains(kw)) {
                    return entry.getKey();
                }
            }
        }
        return "Other";
    }

    public Category matchCategory(String candidateName, List<Category> availableCategories) {
        if (availableCategories.isEmpty()) {
            throw new IllegalStateException("No categories available");
        }
        if (candidateName != null && !candidateName.isBlank()) {
            String target = candidateName.trim().toLowerCase(Locale.ROOT);
            for (Category c : availableCategories) {
                if (c.getName().toLowerCase(Locale.ROOT).equals(target)) {
                    return c;
                }
            }
            for (Category c : availableCategories) {
                if (c.getName().toLowerCase(Locale.ROOT).contains(target)
                    || target.contains(c.getName().toLowerCase(Locale.ROOT))) {
                    return c;
                }
            }
        }
        return availableCategories.stream()
            .filter(c -> c.getName().equalsIgnoreCase("Other"))
            .findFirst()
            .orElse(availableCategories.get(0));
    }
}
