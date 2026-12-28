package com.fintrack.repository;

import com.fintrack.model.Category;
import com.fintrack.model.CategoryType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    @Query("SELECT c FROM Category c WHERE c.type = :type AND (c.user IS NULL OR c.user.id = :userId) ORDER BY c.id ASC")
    List<Category> findAllForUserByType(@Param("userId") Long userId, @Param("type") CategoryType type);

    Optional<Category> findByNameAndTypeAndUserIsNull(String name, CategoryType type);

    List<Category> findByTypeAndUserIsNullOrderByIdAsc(CategoryType type);
}
