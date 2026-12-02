package com.expenseai.tracker.repository;

import com.expenseai.tracker.entity.Category;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    @Query("SELECT c FROM Category c WHERE c.user IS NULL OR c.user.id = :userId ORDER BY c.name ASC")
    List<Category> findAllAvailableForUser(@Param("userId") Long userId);

    @Query("SELECT c FROM Category c WHERE c.id = :id AND (c.user IS NULL OR c.user.id = :userId)")
    Optional<Category> findAccessibleById(@Param("id") Long id, @Param("userId") Long userId);

    @Query("SELECT c FROM Category c WHERE LOWER(c.name) = LOWER(:name) AND (c.user IS NULL OR c.user.id = :userId)")
    Optional<Category> findByNameForUser(@Param("name") String name, @Param("userId") Long userId);

    boolean existsByNameIgnoreCaseAndUserIsNull(String name);

    boolean existsByNameIgnoreCaseAndUserId(String name, Long userId);
}
