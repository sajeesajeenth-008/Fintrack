package com.fintrack.service;

import com.fintrack.dto.BudgetProgressDto;
import com.fintrack.dto.SavingsGoalProgressDto;
import com.fintrack.dto.TransactionItemDto;
import com.fintrack.model.User;
import com.fintrack.repository.ExpenseRepository;
import com.fintrack.repository.IncomeRepository;
import com.fintrack.repository.SavingsGoalRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class DashboardService {

    private final IncomeRepository incomeRepository;
    private final ExpenseRepository expenseRepository;
    private final SavingsGoalRepository savingsGoalRepository;
    private final BudgetService budgetService;
    private final SavingsGoalService savingsGoalService;
    private final TransactionService transactionService;

    public DashboardService(IncomeRepository incomeRepository,
                            ExpenseRepository expenseRepository,
                            SavingsGoalRepository savingsGoalRepository,
                            BudgetService budgetService,
                            SavingsGoalService savingsGoalService,
                            TransactionService transactionService) {
        this.incomeRepository = incomeRepository;
        this.expenseRepository = expenseRepository;
        this.savingsGoalRepository = savingsGoalRepository;
        this.budgetService = budgetService;
        this.savingsGoalService = savingsGoalService;
        this.transactionService = transactionService;
    }

    public Map<String, Object> getDashboardData(User user, int month, int year) {
        YearMonth ym = YearMonth.of(year, month);
        LocalDate start = ym.atDay(1);
        LocalDate end = ym.atEndOfMonth();

        BigDecimal totalIncome = safe(incomeRepository.sumTotalByUserId(user.getId()));
        BigDecimal totalExpenses = safe(expenseRepository.sumTotalByUserId(user.getId()));
        BigDecimal availableBalance = totalIncome.subtract(totalExpenses);
        BigDecimal totalSavings = safe(savingsGoalRepository.sumCurrentSavingsByUserId(user.getId()));

        BigDecimal monthlyIncome = safe(incomeRepository.sumByUserIdAndDateRange(user.getId(), start, end));
        BigDecimal monthlyExpenses = safe(expenseRepository.sumByUserIdAndDateRange(user.getId(), start, end));
        BigDecimal monthlyNetCashFlow = monthlyIncome.subtract(monthlyExpenses);

        List<TransactionItemDto> recentTransactions = transactionService
                .getUnifiedTransactions(user.getId(), null, null, null, null, null, 0, 8)
                .getContent();

        List<BudgetProgressDto> budgetProgress = budgetService.getBudgetsWithProgress(user, month, year);
        List<SavingsGoalProgressDto> savingsGoals = savingsGoalService.getAllWithProgress(user.getId());

        List<Object[]> categoryRows = expenseRepository.sumByCategoryAndDateRange(user.getId(), start, end);
        List<String> expenseLabels = categoryRows.stream().map(r -> (String) r[0]).toList();
        List<BigDecimal> expenseValues = categoryRows.stream().map(r -> (BigDecimal) r[1]).toList();

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("totalIncome", totalIncome);
        data.put("totalExpenses", totalExpenses);
        data.put("availableBalance", availableBalance);
        data.put("totalSavings", totalSavings);
        data.put("monthlyIncome", monthlyIncome);
        data.put("monthlyExpenses", monthlyExpenses);
        data.put("monthlyNetCashFlow", monthlyNetCashFlow);
        data.put("recentTransactions", recentTransactions);
        data.put("budgetProgress", budgetProgress);
        data.put("savingsGoals", savingsGoals);
        data.put("expenseLabels", expenseLabels);
        data.put("expenseValues", expenseValues);
        return data;
    }

    private BigDecimal safe(BigDecimal value) {
        return value != null ? value : BigDecimal.ZERO;
    }
}
