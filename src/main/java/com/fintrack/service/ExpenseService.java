package com.fintrack.service;

import com.fintrack.dto.ExpenseFormDto;
import com.fintrack.model.Category;
import com.fintrack.model.CategoryType;
import com.fintrack.model.Expense;
import com.fintrack.model.User;
import com.fintrack.repository.CategoryRepository;
import com.fintrack.repository.ExpenseRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Service
public class ExpenseService {

    private final ExpenseRepository expenseRepository;
    private final CategoryRepository categoryRepository;
    private final BudgetService budgetService;

    public ExpenseService(ExpenseRepository expenseRepository,
                          CategoryRepository categoryRepository,
                          BudgetService budgetService) {
        this.expenseRepository = expenseRepository;
        this.categoryRepository = categoryRepository;
        this.budgetService = budgetService;
    }

    public List<Expense> getFiltered(Long userId, LocalDate startDate, LocalDate endDate,
                                     Long categoryId, String keyword, String sortBy, String sortDir) {
        String cleanKeyword = (keyword != null && !keyword.trim().isEmpty()) ? keyword.trim() : null;
        String field = "amount".equalsIgnoreCase(sortBy) ? "amount" : "expenseDate";
        Sort.Direction direction = "asc".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Sort sort = Sort.by(direction, field).and(Sort.by(Sort.Direction.DESC, "createdAt"));

        return expenseRepository.findFiltered(userId, startDate, endDate, categoryId, cleanKeyword, sort);
    }

    public Expense getOwnedExpense(User user, Long id) {
        return expenseRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new IllegalArgumentException("Expense record not found or access denied."));
    }

    @Transactional
    public Expense create(User user, ExpenseFormDto dto) {
        Category category = categoryRepository.findById(dto.getCategoryId())
                .filter(c -> c.getType() == CategoryType.EXPENSE)
                .orElseThrow(() -> new IllegalArgumentException("Invalid expense category."));

        Expense expense = new Expense();
        expense.setUser(user);
        expense.setCategory(category);
        expense.setAmount(dto.getAmount());
        expense.setPaymentMethod(dto.getPaymentMethod());
        expense.setDescription(dto.getDescription() != null ? dto.getDescription().trim() : null);
        expense.setExpenseDate(dto.getExpenseDate());

        Expense saved = expenseRepository.save(expense);
        budgetService.evaluateThresholdForCategoryMonth(
                user, category.getId(),
                saved.getExpenseDate().getMonthValue(),
                saved.getExpenseDate().getYear());
        return saved;
    }

    @Transactional
    public Expense update(User user, Long id, ExpenseFormDto dto) {
        Expense expense = getOwnedExpense(user, id);
        Category category = categoryRepository.findById(dto.getCategoryId())
                .filter(c -> c.getType() == CategoryType.EXPENSE)
                .orElseThrow(() -> new IllegalArgumentException("Invalid expense category."));

        expense.setCategory(category);
        expense.setAmount(dto.getAmount());
        expense.setPaymentMethod(dto.getPaymentMethod());
        expense.setDescription(dto.getDescription() != null ? dto.getDescription().trim() : null);
        expense.setExpenseDate(dto.getExpenseDate());

        Expense saved = expenseRepository.save(expense);
        budgetService.evaluateThresholdForCategoryMonth(
                user, category.getId(),
                saved.getExpenseDate().getMonthValue(),
                saved.getExpenseDate().getYear());
        return saved;
    }

    @Transactional
    public void delete(User user, Long id) {
        Expense expense = getOwnedExpense(user, id);
        expenseRepository.delete(expense);
    }

    public BigDecimal sumList(List<Expense> list) {
        return list.stream().map(Expense::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
