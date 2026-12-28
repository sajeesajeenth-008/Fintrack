package com.fintrack.repository;

import com.fintrack.model.Budget;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface BudgetRepository extends JpaRepository<Budget, Long> {

    List<Budget> findByUserIdAndBudgetMonthAndBudgetYearOrderByCategoryNameAsc(
            Long userId, int budgetMonth, int budgetYear);

    Optional<Budget> findByIdAndUserId(Long id, Long userId);

    Optional<Budget> findByUserIdAndCategoryIdAndBudgetMonthAndBudgetYear(
            Long userId, Long categoryId, int budgetMonth, int budgetYear);
}
