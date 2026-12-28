package com.fintrack.controller;

import com.fintrack.dto.IncomeFormDto;
import com.fintrack.model.CategoryType;
import com.fintrack.model.Income;
import com.fintrack.model.User;
import com.fintrack.repository.CategoryRepository;
import com.fintrack.service.IncomeService;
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
@RequestMapping("/income")
public class IncomeController {

    private final IncomeService incomeService;
    private final CategoryRepository categoryRepository;
    private final UserService userService;

    public IncomeController(IncomeService incomeService,
                            CategoryRepository categoryRepository,
                            UserService userService) {
        this.incomeService = incomeService;
        this.categoryRepository = categoryRepository;
        this.userService = userService;
    }

    @GetMapping
    public String list(
            Authentication authentication,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) Long categoryId,
            Model model) {

        User user = userService.findByEmail(authentication.getName());
        List<Income> incomes = incomeService.getFiltered(user.getId(), startDate, endDate, categoryId);

        model.addAttribute("incomes", incomes);
        model.addAttribute("totalFilteredIncome", incomeService.sumList(incomes));
        model.addAttribute("categories", categoryRepository.findAllForUserByType(user.getId(), CategoryType.INCOME));
        model.addAttribute("incomeForm", new IncomeFormDto());
        model.addAttribute("startDate", startDate);
        model.addAttribute("endDate", endDate);
        model.addAttribute("selectedCategoryId", categoryId);
        model.addAttribute("activePage", "income");
        return "income/list";
    }

    @PostMapping("/add")
    public String add(
            Authentication authentication,
            @Valid @ModelAttribute("incomeForm") IncomeFormDto dto,
            BindingResult bindingResult,
            RedirectAttributes redirectAttributes) {

        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Please provide valid income details.");
            return "redirect:/income";
        }
        User user = userService.findByEmail(authentication.getName());
        try {
            incomeService.create(user, dto);
            redirectAttributes.addFlashAttribute("successMessage", "Income recorded successfully.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/income";
    }

    @GetMapping("/edit/{id}")
    public String editPage(Authentication authentication, @PathVariable Long id, Model model) {
        User user = userService.findByEmail(authentication.getName());
        Income income = incomeService.getOwnedIncome(user, id);

        IncomeFormDto form = new IncomeFormDto();
        form.setAmount(income.getAmount());
        form.setCategoryId(income.getCategory().getId());
        form.setDescription(income.getDescription());
        form.setIncomeDate(income.getIncomeDate());

        model.addAttribute("incomeId", id);
        model.addAttribute("incomeForm", form);
        model.addAttribute("categories", categoryRepository.findAllForUserByType(user.getId(), CategoryType.INCOME));
        model.addAttribute("activePage", "income");
        return "income/edit";
    }

    @PostMapping("/edit/{id}")
    public String update(
            Authentication authentication,
            @PathVariable Long id,
            @Valid @ModelAttribute("incomeForm") IncomeFormDto dto,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes) {

        User user = userService.findByEmail(authentication.getName());
        if (bindingResult.hasErrors()) {
            model.addAttribute("incomeId", id);
            model.addAttribute("categories", categoryRepository.findAllForUserByType(user.getId(), CategoryType.INCOME));
            model.addAttribute("activePage", "income");
            return "income/edit";
        }
        incomeService.update(user, id, dto);
        redirectAttributes.addFlashAttribute("successMessage", "Income updated successfully.");
        return "redirect:/income";
    }

    @PostMapping("/delete/{id}")
    public String delete(Authentication authentication, @PathVariable Long id, RedirectAttributes redirectAttributes) {
        User user = userService.findByEmail(authentication.getName());
        incomeService.delete(user, id);
        redirectAttributes.addFlashAttribute("successMessage", "Income record deleted.");
        return "redirect:/income";
    }
}
