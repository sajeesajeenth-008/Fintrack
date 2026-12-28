package com.fintrack.service;

import com.fintrack.dto.BudgetProgressDto;
import com.fintrack.model.User;
import com.fintrack.repository.ExpenseRepository;
import com.fintrack.repository.IncomeRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

@Service
public class AiAssistantService {

    private final IncomeRepository incomeRepository;
    private final ExpenseRepository expenseRepository;
    private final BudgetService budgetService;
    private final FormatHelper formatHelper;

    public AiAssistantService(IncomeRepository incomeRepository,
                              ExpenseRepository expenseRepository,
                              BudgetService budgetService,
                              FormatHelper formatHelper) {
        this.incomeRepository = incomeRepository;
        this.expenseRepository = expenseRepository;
        this.budgetService = budgetService;
        this.formatHelper = formatHelper;
    }

    public List<String> generateInsights(User user) {
        List<String> insights = new ArrayList<>();
        YearMonth currentYm = YearMonth.now();
        LocalDate start = currentYm.atDay(1);
        LocalDate end = currentYm.atEndOfMonth();
        String cur = user.getPreferredCurrency();

        BigDecimal monthIncome = safe(incomeRepository.sumByUserIdAndDateRange(user.getId(), start, end));
        BigDecimal monthExpense = safe(expenseRepository.sumByUserIdAndDateRange(user.getId(), start, end));

        if (monthIncome.compareTo(BigDecimal.ZERO) == 0 && monthExpense.compareTo(BigDecimal.ZERO) == 0) {
            insights.add("Start recording your income and expenses this month so I can analyze your spending habits and suggest personalized savings targets.");
            return insights;
        }

        // 1. Top expense category + 10% reduction suggestion
        List<Object[]> topCategories = expenseRepository.sumByCategoryAndDateRange(user.getId(), start, end);
        if (!topCategories.isEmpty()) {
            String topCategory = (String) topCategories.get(0)[0];
            BigDecimal topAmount = (BigDecimal) topCategories.get(0)[1];
            BigDecimal tenPercentSavings = topAmount.multiply(BigDecimal.valueOf(0.10)).setScale(2, RoundingMode.HALF_UP);
            insights.add("You spent " + formatHelper.money(topAmount, cur) + " on " + topCategory
                    + " this month. Reducing this expense by 10% could help you save "
                    + formatHelper.money(tenPercentSavings, cur) + ".");
        }

        // 2. Discretionary / unnecessary spending check
        for (Object[] row : topCategories) {
            String cat = (String) row[0];
            BigDecimal amt = (BigDecimal) row[1];
            if (("Entertainment".equalsIgnoreCase(cat) || "Shopping".equalsIgnoreCase(cat))
                    && monthIncome.compareTo(BigDecimal.ZERO) > 0) {
                double share = amt.multiply(BigDecimal.valueOf(100))
                        .divide(monthIncome, 1, RoundingMode.HALF_UP).doubleValue();
                if (share > 15.0) {
                    insights.add("Discretionary spending alert: " + cat + " accounts for " + share
                            + "% of your monthly income (" + formatHelper.money(amt, cur)
                            + "). Consider capping it below 10% to boost savings.");
                }
            }
        }

        // 3. Realistic savings target (50/30/20 rule)
        if (monthIncome.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal target20 = monthIncome.multiply(BigDecimal.valueOf(0.20)).setScale(2, RoundingMode.HALF_UP);
            BigDecimal net = monthIncome.subtract(monthExpense);
            if (net.compareTo(target20) >= 0) {
                insights.add("Great discipline! Your current monthly surplus is " + formatHelper.money(net, cur)
                        + ", which meets or exceeds the recommended 20% savings target ("
                        + formatHelper.money(target20, cur) + ").");
            } else if (net.compareTo(BigDecimal.ZERO) > 0) {
                insights.add("Based on your monthly income, a realistic 20% savings target is "
                        + formatHelper.money(target20, cur) + ". You currently have "
                        + formatHelper.money(net, cur) + " left—try trimming non-essential categories to close the gap.");
            } else {
                insights.add("Warning: Your expenses (" + formatHelper.money(monthExpense, cur)
                        + ") exceed your income (" + formatHelper.money(monthIncome, cur)
                        + ") this month. Review your top spending categories immediately.");
            }
        }

        // 4. Budget health check
        List<BudgetProgressDto> budgets = budgetService.getBudgetsWithProgress(user, currentYm.getMonthValue(), currentYm.getYear());
        if (budgets.isEmpty()) {
            insights.add("You haven't set any monthly budgets for this month yet. Setting category limits for Food and Transportation is a great first step.");
        } else {
            for (BudgetProgressDto b : budgets) {
                if (b.getUsagePercentage() >= 80.0) {
                    insights.add("Budget focus: Your " + b.getCategoryName() + " budget is at "
                            + String.format("%.1f%%", b.getUsagePercentage()) + " usage ("
                            + formatHelper.money(b.getSpentAmount(), cur) + " of "
                            + formatHelper.money(b.getBudgetAmount(), cur) + ").");
                }
            }
        }

        return insights;
    }

    public String answerQuestion(User user, String question) {
        if (question == null || question.isBlank()) {
            return "Ask me about your spending, top category, savings target, or budget status!";
        }
        String q = question.toLowerCase();
        YearMonth currentYm = YearMonth.now();
        LocalDate start = currentYm.atDay(1);
        LocalDate end = currentYm.atEndOfMonth();
        String cur = user.getPreferredCurrency();

        BigDecimal monthIncome = safe(incomeRepository.sumByUserIdAndDateRange(user.getId(), start, end));
        BigDecimal monthExpense = safe(expenseRepository.sumByUserIdAndDateRange(user.getId(), start, end));
        List<Object[]> topCategories = expenseRepository.sumByCategoryAndDateRange(user.getId(), start, end);

        if (q.contains("save") || q.contains("saving")) {
            BigDecimal recommended = monthIncome.multiply(BigDecimal.valueOf(0.20)).setScale(2, RoundingMode.HALF_UP);
            return "With a monthly income of " + formatHelper.money(monthIncome, cur)
                    + ", aiming to save 20% (" + formatHelper.money(recommended, cur)
                    + ") per month is a healthy target. Remember: I only provide advice and never move funds without your explicit action.";
        }
        if (q.contains("spend") || q.contains("expense") || q.contains("food") || q.contains("top")) {
            if (topCategories.isEmpty()) {
                return "You have no recorded expenses this month yet.";
            }
            String topCat = (String) topCategories.get(0)[0];
            BigDecimal topAmt = (BigDecimal) topCategories.get(0)[1];
            return "Your total expenses this month are " + formatHelper.money(monthExpense, cur)
                    + ". Your highest spending category is " + topCat + " at "
                    + formatHelper.money(topAmt, cur) + ".";
        }
        if (q.contains("budget")) {
            List<BudgetProgressDto> budgets = budgetService.getBudgetsWithProgress(user, currentYm.getMonthValue(), currentYm.getYear());
            if (budgets.isEmpty()) {
                return "You have no budgets configured for this month. Visit the Budgets page to set category limits.";
            }
            long overCount = budgets.stream().filter(b -> b.getUsagePercentage() >= 80.0).count();
            return "You have " + budgets.size() + " active budget(s) this month, and " + overCount
                    + " of them are at or above 80% utilization.";
        }
        return "This month you have earned " + formatHelper.money(monthIncome, cur)
                + " and spent " + formatHelper.money(monthExpense, cur)
                + ". Try asking about your top expenses, budget status, or savings targets!";
    }

    private BigDecimal safe(BigDecimal val) {
        return val != null ? val : BigDecimal.ZERO;
    }
}
