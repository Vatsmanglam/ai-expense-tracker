package com.expenseai.tracker.config;

import com.expenseai.tracker.entity.Category;
import com.expenseai.tracker.repository.CategoryRepository;
import java.util.List;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Seeds global default expense categories idempotently at application startup.
 */
@Component
public class CategoryDataSeeder implements CommandLineRunner {

    private record DefaultCategory(String name, String icon, String colorHex) {}

    private static final List<DefaultCategory> DEFAULTS = List.of(
        new DefaultCategory("Food & Dining", "utensils", "#F97316"),
        new DefaultCategory("Transport", "car", "#3B82F6"),
        new DefaultCategory("Shopping", "shopping-bag", "#EC4899"),
        new DefaultCategory("Bills & Utilities", "zap", "#EAB308"),
        new DefaultCategory("Rent & Housing", "home", "#8B5CF6"),
        new DefaultCategory("Health", "heart-pulse", "#EF4444"),
        new DefaultCategory("Entertainment", "film", "#06B6D4"),
        new DefaultCategory("Education", "book-open", "#10B981"),
        new DefaultCategory("Other", "tag", "#64748B")
    );

    private final CategoryRepository categoryRepository;

    public CategoryDataSeeder(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @Override
    @Transactional
    public void run(String... args) {
        for (DefaultCategory def : DEFAULTS) {
            if (!categoryRepository.existsByNameIgnoreCaseAndUserIsNull(def.name())) {
                categoryRepository.save(new Category(def.name(), def.icon(), def.colorHex(), null));
            }
        }
    }
}
