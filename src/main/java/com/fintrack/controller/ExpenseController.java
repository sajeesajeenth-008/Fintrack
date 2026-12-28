package com.fintrack.controller;

import com.fintrack.dto.ExpenseFormDto;
import com.fintrack.model.CategoryType;
import com.fintrack.model.Expense;
import com.fintrack.model.PaymentMethod;
import com.fintrack.model.User;
import com.fintrack.repository.CategoryRepository;
import com.fintrack.service.ExpenseService;
import com.fintrack.service.UserService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.List;

@Controller
@RequestMapping("/expenses")
public class ExpenseController {

    private final ExpenseService expenseService;
    private final CategoryRepository categoryRepository;
    private final UserService userService;

    public ExpenseController(ExpenseService expenseService,
                             CategoryRepository categoryRepository,
                             UserService userService) {
        this.expenseService = expenseService;
        this.categoryRepository = categoryRepository;
        this.userService = userService;
    }

    @GetMapping
    public String list(
            Authentication authentication,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "date") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir,
            Model model) {

        User user = userService.findByEmail(authentication.getName());
        List<Expense> expenses = expenseService.getFiltered(
                user.getId(), startDate, endDate, categoryId, keyword, sortBy, sortDir);

        model.addAttribute("expenses", expenses);
        model.addAttribute("totalFilteredExpenses", expenseService.sumList(expenses));
        model.addAttribute("categories", categoryRepository.findAllForUserByType(user.getId(), CategoryType.EXPENSE));
        model.addAttribute("paymentMethods", PaymentMethod.values());
        model.addAttribute("expenseForm", new ExpenseFormDto());
        model.addAttribute("startDate", startDate);
        model.addAttribute("endDate", endDate);
        model.addAttribute("selectedCategoryId", categoryId);
        model.addAttribute("keyword", keyword);
        model.addAttribute("sortBy", sortBy);
        model.addAttribute("sortDir", sortDir);
        model.addAttribute("activePage", "expenses");
        return "expenses/list";
    }

    @PostMapping("/add")
    public String add(
            Authentication authentication,
            @Valid @ModelAttribute("expenseForm") ExpenseFormDto dto,
            BindingResult bindingResult,
            RedirectAttributes redirectAttributes) {

        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Please provide valid expense details.");
            return "redirect:/expenses";
        }
        User user = userService.findByEmail(authentication.getName());
        try {
            expenseService.create(user, dto);
            redirectAttributes.addFlashAttribute("successMessage", "Expense recorded successfully.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/expenses";
    }

    @GetMapping("/edit/{id}")
    public String editPage(Authentication authentication, @PathVariable Long id, Model model) {
        User user = userService.findByEmail(authentication.getName());
        Expense expense = expenseService.getOwnedExpense(user, id);

        ExpenseFormDto form = new ExpenseFormDto();
        form.setAmount(expense.getAmount());
        form.setCategoryId(expense.getCategory().getId());
        form.setPaymentMethod(expense.getPaymentMethod());
        form.setDescription(expense.getDescription());
        form.setExpenseDate(expense.getExpenseDate());

        model.addAttribute("expenseId", id);
        model.addAttribute("expenseForm", form);
        model.addAttribute("categories", categoryRepository.findAllForUserByType(user.getId(), CategoryType.EXPENSE));
        model.addAttribute("paymentMethods", PaymentMethod.values());
        model.addAttribute("activePage", "expenses");
        return "expenses/edit";
    }

    @PostMapping("/edit/{id}")
    public String update(
            Authentication authentication,
            @PathVariable Long id,
            @Valid @ModelAttribute("expenseForm") ExpenseFormDto dto,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes) {

        User user = userService.findByEmail(authentication.getName());
        if (bindingResult.hasErrors()) {
            model.addAttribute("expenseId", id);
            model.addAttribute("categories", categoryRepository.findAllForUserByType(user.getId(), CategoryType.EXPENSE));
            model.addAttribute("paymentMethods", PaymentMethod.values());
            model.addAttribute("activePage", "expenses");
            return "expenses/edit";
        }
        expenseService.update(user, id, dto);
        redirectAttributes.addFlashAttribute("successMessage", "Expense updated successfully.");
        return "redirect:/expenses";
    }

    @PostMapping("/delete/{id}")
    public String delete(Authentication authentication, @PathVariable Long id, RedirectAttributes redirectAttributes) {
        User user = userService.findByEmail(authentication.getName());
        expenseService.delete(user, id);
        redirectAttributes.addFlashAttribute("successMessage", "Expense record deleted.");
        return "redirect:/expenses";
    }
}
