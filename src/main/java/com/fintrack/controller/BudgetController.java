package com.fintrack.controller;

import com.fintrack.dto.BudgetFormDto;
import com.fintrack.dto.BudgetProgressDto;
import com.fintrack.model.Budget;
import com.fintrack.model.CategoryType;
import com.fintrack.model.User;
import com.fintrack.repository.CategoryRepository;
import com.fintrack.service.BudgetService;
import com.fintrack.service.UserService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.Month;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;

@Controller
@RequestMapping("/budgets")
public class BudgetController {

    private final BudgetService budgetService;
    private final CategoryRepository categoryRepository;
    private final UserService userService;

    public BudgetController(BudgetService budgetService,
                            CategoryRepository categoryRepository,
                            UserService userService) {
        this.budgetService = budgetService;
        this.categoryRepository = categoryRepository;
        this.userService = userService;
    }

    @GetMapping
    public String list(
            Authentication authentication,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Integer year,
            Model model) {

        User user = userService.findByEmail(authentication.getName());
        LocalDate now = LocalDate.now();
        int selectedMonth = (month != null && month >= 1 && month <= 12) ? month : now.getMonthValue();
        int selectedYear = (year != null && year >= 2000 && year <= 2100) ? year : now.getYear();

        List<BudgetProgressDto> budgets = budgetService.getBudgetsWithProgress(user, selectedMonth, selectedYear);
        BigDecimal totalBudget = budgets.stream().map(BudgetProgressDto::getBudgetAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalSpent = budgets.stream().map(BudgetProgressDto::getSpentAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BudgetFormDto form = new BudgetFormDto();
        form.setBudgetMonth(selectedMonth);
        form.setBudgetYear(selectedYear);

        model.addAttribute("budgets", budgets);
        model.addAttribute("totalBudget", totalBudget);
        model.addAttribute("totalSpent", totalSpent);
        model.addAttribute("totalRemaining", totalBudget.subtract(totalSpent));
        model.addAttribute("overallPercentage", budgetService.calculateUsagePercentage(totalSpent, totalBudget));
        model.addAttribute("categories", categoryRepository.findAllForUserByType(user.getId(), CategoryType.EXPENSE));
        model.addAttribute("budgetForm", form);
        model.addAttribute("selectedMonth", selectedMonth);
        model.addAttribute("selectedYear", selectedYear);
        model.addAttribute("selectedMonthName",
                Month.of(selectedMonth).getDisplayName(TextStyle.FULL, Locale.ENGLISH));
        model.addAttribute("activePage", "budgets");
        return "budgets/list";
    }

    @PostMapping("/add")
    public String add(
            Authentication authentication,
            @Valid @ModelAttribute("budgetForm") BudgetFormDto dto,
            BindingResult bindingResult,
            RedirectAttributes redirectAttributes) {

        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Please provide valid budget details.");
            return "redirect:/budgets?month=" + dto.getBudgetMonth() + "&year=" + dto.getBudgetYear();
        }
        User user = userService.findByEmail(authentication.getName());
        try {
            budgetService.createOrUpdate(user, dto, null);
            redirectAttributes.addFlashAttribute("successMessage", "Monthly budget created successfully.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/budgets?month=" + dto.getBudgetMonth() + "&year=" + dto.getBudgetYear();
    }

    @GetMapping("/edit/{id}")
    public String editPage(Authentication authentication, @PathVariable Long id, Model model) {
        User user = userService.findByEmail(authentication.getName());
        Budget budget = budgetService.getOwnedBudget(user, id);

        BudgetFormDto form = new BudgetFormDto();
        form.setCategoryId(budget.getCategory().getId());
        form.setAmount(budget.getAmount());
        form.setBudgetMonth(budget.getBudgetMonth());
        form.setBudgetYear(budget.getBudgetYear());

        model.addAttribute("budgetId", id);
        model.addAttribute("budgetForm", form);
        model.addAttribute("categories", categoryRepository.findAllForUserByType(user.getId(), CategoryType.EXPENSE));
        model.addAttribute("activePage", "budgets");
        return "budgets/edit";
    }

    @PostMapping("/edit/{id}")
    public String update(
            Authentication authentication,
            @PathVariable Long id,
            @Valid @ModelAttribute("budgetForm") BudgetFormDto dto,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes) {

        User user = userService.findByEmail(authentication.getName());
        if (bindingResult.hasErrors()) {
            model.addAttribute("budgetId", id);
            model.addAttribute("categories", categoryRepository.findAllForUserByType(user.getId(), CategoryType.EXPENSE));
            model.addAttribute("activePage", "budgets");
            return "budgets/edit";
        }
        budgetService.createOrUpdate(user, dto, id);
        redirectAttributes.addFlashAttribute("successMessage", "Budget updated successfully.");
        return "redirect:/budgets?month=" + dto.getBudgetMonth() + "&year=" + dto.getBudgetYear();
    }

    @PostMapping("/delete/{id}")
    public String delete(Authentication authentication, @PathVariable Long id, RedirectAttributes redirectAttributes) {
        User user = userService.findByEmail(authentication.getName());
        budgetService.delete(user, id);
        redirectAttributes.addFlashAttribute("successMessage", "Budget deleted.");
        return "redirect:/budgets";
    }
}
