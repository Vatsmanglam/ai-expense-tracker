package com.expenseai.tracker.service;

import com.expenseai.tracker.dto.CategoryRequest;
import com.expenseai.tracker.dto.CategoryResponse;
import com.expenseai.tracker.entity.Category;
import com.expenseai.tracker.entity.User;
import com.expenseai.tracker.exception.BadRequestException;
import com.expenseai.tracker.exception.DuplicateResourceException;
import com.expenseai.tracker.exception.ResourceNotFoundException;
import com.expenseai.tracker.repository.CategoryRepository;
import com.expenseai.tracker.repository.UserRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final UserRepository userRepository;

    public CategoryService(CategoryRepository categoryRepository, UserRepository userRepository) {
        this.categoryRepository = categoryRepository;
        this.userRepository = userRepository;
    }

    public List<CategoryResponse> listForUser(Long userId) {
        return categoryRepository.findAllAvailableForUser(userId).stream()
            .map(this::toResponse)
            .toList();
    }

    @Transactional
    public CategoryResponse createCustomCategory(Long userId, CategoryRequest request) {
        String cleanName = request.name().trim();
        if (categoryRepository.existsByNameIgnoreCaseAndUserIsNull(cleanName)
            || categoryRepository.existsByNameIgnoreCaseAndUserId(cleanName, userId)) {
            throw new DuplicateResourceException("Category '" + cleanName + "' already exists");
        }
        User user = userRepository.getReferenceById(userId);
        String icon = (request.icon() == null || request.icon().isBlank()) ? "tag" : request.icon().trim();
        String color = (request.colorHex() == null || request.colorHex().isBlank()) ? "#6366F1" : request.colorHex().trim();
        Category saved = categoryRepository.save(new Category(cleanName, icon, color, user));
        return toResponse(saved);
    }

    @Transactional
    public void deleteCustomCategory(Long userId, Long categoryId) {
        Category category = categoryRepository.findById(categoryId)
            .orElseThrow(() -> new ResourceNotFoundException("Category not found"));
        if (category.getUser() == null || !category.getUser().getId().equals(userId)) {
            throw new BadRequestException("System default or other users' categories cannot be deleted");
        }
        categoryRepository.delete(category);
    }

    private CategoryResponse toResponse(Category c) {
        return new CategoryResponse(c.getId(), c.getName(), c.getIcon(), c.getColorHex(), c.getUser() != null);
    }
}
