package com.fintrack.service;

import com.fintrack.dto.BudgetFormDto;
import com.fintrack.dto.BudgetProgressDto;
import com.fintrack.model.*;
import com.fintrack.repository.BudgetRepository;
import com.fintrack.repository.CategoryRepository;
import com.fintrack.repository.ExpenseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Optional;

@Service
public class BudgetService {

    private final BudgetRepository budgetRepository;
    private final CategoryRepository categoryRepository;
    private final ExpenseRepository expenseRepository;
    private final NotificationService notificationService;
    private final FormatHelper formatHelper;

    public BudgetService(BudgetRepository budgetRepository,
                         CategoryRepository categoryRepository,
                         ExpenseRepository expenseRepository,
                         NotificationService notificationService,
                         FormatHelper formatHelper) {
        this.budgetRepository = budgetRepository;
        this.categoryRepository = categoryRepository;
        this.expenseRepository = expenseRepository;
        this.notificationService = notificationService;
        this.formatHelper = formatHelper;
    }

    public List<BudgetProgressDto> getBudgetsWithProgress(User user, int month, int year) {
        YearMonth ym = YearMonth.of(year, month);
        LocalDate start = ym.atDay(1);
        LocalDate end = ym.atEndOfMonth();

        List<Budget> budgets = budgetRepository
                .findByUserIdAndBudgetMonthAndBudgetYearOrderByCategoryNameAsc(user.getId(), month, year);

        return budgets.stream().map(b -> {
            BigDecimal spent = expenseRepository.sumByUserIdAndCategoryAndDateRange(
                    user.getId(), b.getCategory().getId(), start, end);
            return toProgressDto(b, spent);
        }).toList();
    }

    public Budget getOwnedBudget(User user, Long budgetId) {
        return budgetRepository.findByIdAndUserId(budgetId, user.getId())
                .orElseThrow(() -> new IllegalArgumentException("Budget not found or access denied."));
    }

    @Transactional
    public Budget createOrUpdate(User user, BudgetFormDto dto, Long existingId) {
        Category category = categoryRepository.findById(dto.getCategoryId())
                .filter(c -> c.getType() == CategoryType.EXPENSE)
                .orElseThrow(() -> new IllegalArgumentException("Invalid expense category."));

        Budget budget;
        if (existingId != null) {
            budget = getOwnedBudget(user, existingId);
        } else {
            Optional<Budget> existing = budgetRepository.findByUserIdAndCategoryIdAndBudgetMonthAndBudgetYear(
                    user.getId(), category.getId(), dto.getBudgetMonth(), dto.getBudgetYear());
            if (existing.isPresent()) {
                throw new IllegalArgumentException("A budget for " + category.getName()
                        + " already exists for " + dto.getBudgetMonth() + "/" + dto.getBudgetYear() + ".");
            }
            budget = new Budget();
            budget.setUser(user);
        }

        budget.setCategory(category);
        budget.setBudgetMonth(dto.getBudgetMonth());
        budget.setBudgetYear(dto.getBudgetYear());
        budget.setAmount(dto.getAmount());
        Budget saved = budgetRepository.save(budget);

        evaluateThresholdForCategoryMonth(user, category.getId(), dto.getBudgetMonth(), dto.getBudgetYear());
        return saved;
    }

    @Transactional
    public void delete(User user, Long budgetId) {
        Budget budget = getOwnedBudget(user, budgetId);
        budgetRepository.delete(budget);
    }

    @Transactional
    public void evaluateThresholdForCategoryMonth(User user, Long categoryId, int month, int year) {
        Optional<Budget> optBudget = budgetRepository.findByUserIdAndCategoryIdAndBudgetMonthAndBudgetYear(
                user.getId(), categoryId, month, year);
        if (optBudget.isEmpty() || !user.isBudgetAlertsEnabled()) {
            return;
        }

        Budget budget = optBudget.get();
        YearMonth ym = YearMonth.of(year, month);
        BigDecimal spent = expenseRepository.sumByUserIdAndCategoryAndDateRange(
                user.getId(), categoryId, ym.atDay(1), ym.atEndOfMonth());

        double pct = calculateUsagePercentage(spent, budget.getAmount());
        String catName = budget.getCategory().getName();
        String periodKey = year + "-" + month + "-" + categoryId;
        String formattedSpent = formatHelper.money(spent, user.getPreferredCurrency());
        String formattedLimit = formatHelper.money(budget.getAmount(), user.getPreferredCurrency());

        if (pct > 100.0 && !budget.isAlertOverSent()) {
            notificationService.createIfNotExists(
                    user,
                    "Overspending Alert: " + catName,
                    "You have exceeded your " + catName + " budget (" + formattedSpent + " / " + formattedLimit + ").",
                    NotificationType.OVERSPENDING,
                    "BUDGET_OVER_" + periodKey);
            budget.setAlertOverSent(true);
            budget.setAlert100Sent(true);
            budget.setAlert80Sent(true);
            budget.setAlert50Sent(true);
        } else if (pct >= 100.0 && !budget.isAlert100Sent()) {
            notificationService.createIfNotExists(
                    user,
                    "Budget Limit Reached: " + catName,
                    "You have reached 100% of your " + catName + " budget (" + formattedSpent + " / " + formattedLimit + ").",
                    NotificationType.BUDGET_LIMIT,
                    "BUDGET_100_" + periodKey);
            budget.setAlert100Sent(true);
            budget.setAlert80Sent(true);
            budget.setAlert50Sent(true);
        } else if (pct >= 80.0 && !budget.isAlert80Sent()) {
            notificationService.createIfNotExists(
                    user,
                    "Budget Warning (80%): " + catName,
                    "You have used " + String.format("%.1f%%", pct) + " of your " + catName + " budget.",
                    NotificationType.BUDGET_WARNING,
                    "BUDGET_80_" + periodKey);
            budget.setAlert80Sent(true);
            budget.setAlert50Sent(true);
        } else if (pct >= 50.0 && !budget.isAlert50Sent()) {
            notificationService.createIfNotExists(
                    user,
                    "Budget Update (50%): " + catName,
                    "You have reached 50% of your " + catName + " budget (" + formattedSpent + " / " + formattedLimit + ").",
                    NotificationType.BUDGET_INFO,
                    "BUDGET_50_" + periodKey);
            budget.setAlert50Sent(true);
        }

        budgetRepository.save(budget);
    }

    public double calculateUsagePercentage(BigDecimal spent, BigDecimal budgetAmount) {
        if (spent == null) spent = BigDecimal.ZERO;
        if (budgetAmount == null || budgetAmount.compareTo(BigDecimal.ZERO) <= 0) {
            return spent.compareTo(BigDecimal.ZERO) > 0 ? 100.0 : 0.0;
        }
        return spent.multiply(BigDecimal.valueOf(100))
                .divide(budgetAmount, 2, RoundingMode.HALF_UP)
                .doubleValue();
    }

    private BudgetProgressDto toProgressDto(Budget b, BigDecimal spent) {
        BigDecimal safeSpent = spent != null ? spent : BigDecimal.ZERO;
        BigDecimal remaining = b.getAmount().subtract(safeSpent);
        double pct = calculateUsagePercentage(safeSpent, b.getAmount());

        String level = "NORMAL";
        if (pct > 100.0) level = "OVER";
        else if (pct >= 100.0) level = "LIMIT";
        else if (pct >= 80.0) level = "WARNING";
        else if (pct >= 50.0) level = "INFO";

        BudgetProgressDto dto = new BudgetProgressDto();
        dto.setId(b.getId());
        dto.setCategoryId(b.getCategory().getId());
        dto.setCategoryName(b.getCategory().getName());
        dto.setCategoryIcon(b.getCategory().getIcon());
        dto.setBudgetMonth(b.getBudgetMonth());
        dto.setBudgetYear(b.getBudgetYear());
        dto.setBudgetAmount(b.getAmount());
        dto.setSpentAmount(safeSpent);
        dto.setRemainingAmount(remaining);
        dto.setUsagePercentage(pct);
        dto.setStatusLevel(level);
        return dto;
    }
}
