package com.fintrack.controller;

import com.fintrack.dto.SavingsGoalFormDto;
import com.fintrack.dto.SavingsGoalProgressDto;
import com.fintrack.model.SavingsGoal;
import com.fintrack.model.User;
import com.fintrack.service.SavingsGoalService;
import com.fintrack.service.UserService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.List;

@Controller
@RequestMapping("/savings")
public class SavingsController {

    private final SavingsGoalService savingsGoalService;
    private final UserService userService;

    public SavingsController(SavingsGoalService savingsGoalService, UserService userService) {
        this.savingsGoalService = savingsGoalService;
        this.userService = userService;
    }

    @GetMapping
    public String list(Authentication authentication, Model model) {
        User user = userService.findByEmail(authentication.getName());
        List<SavingsGoalProgressDto> goals = savingsGoalService.getAllWithProgress(user.getId());
        BigDecimal totalSaved = goals.stream().map(SavingsGoalProgressDto::getCurrentAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalTarget = goals.stream().map(SavingsGoalProgressDto::getTargetAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        model.addAttribute("goals", goals);
        model.addAttribute("totalSaved", totalSaved);
        model.addAttribute("totalTarget", totalTarget);
        model.addAttribute("transactions", savingsGoalService.getRecentTransactions(user.getId()));
        model.addAttribute("goalForm", new SavingsGoalFormDto());
        model.addAttribute("activePage", "savings");
        return "savings/list";
    }

    @PostMapping("/add")
    public String add(
            Authentication authentication,
            @Valid @ModelAttribute("goalForm") SavingsGoalFormDto dto,
            BindingResult bindingResult,
            RedirectAttributes redirectAttributes) {

        if (bindingResult.hasErrors()) {
            redirectAttributes.addFlashAttribute("errorMessage", "Please provide valid savings goal details.");
            return "redirect:/savings";
        }
        User user = userService.findByEmail(authentication.getName());
        savingsGoalService.create(user, dto);
        redirectAttributes.addFlashAttribute("successMessage", "Savings goal created!");
        return "redirect:/savings";
    }

    @GetMapping("/edit/{id}")
    public String editPage(Authentication authentication, @PathVariable Long id, Model model) {
        User user = userService.findByEmail(authentication.getName());
        SavingsGoal goal = savingsGoalService.getOwnedGoal(user, id);

        SavingsGoalFormDto form = new SavingsGoalFormDto();
        form.setGoalName(goal.getGoalName());
        form.setTargetAmount(goal.getTargetAmount());
        form.setCurrentAmount(goal.getCurrentAmount());
        form.setTargetDate(goal.getTargetDate());

        model.addAttribute("goalId", id);
        model.addAttribute("goalForm", form);
        model.addAttribute("activePage", "savings");
        return "savings/edit";
    }

    @PostMapping("/edit/{id}")
    public String update(
            Authentication authentication,
            @PathVariable Long id,
            @Valid @ModelAttribute("goalForm") SavingsGoalFormDto dto,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes) {

        if (bindingResult.hasErrors()) {
            model.addAttribute("goalId", id);
            model.addAttribute("activePage", "savings");
            return "savings/edit";
        }
        User user = userService.findByEmail(authentication.getName());
        savingsGoalService.update(user, id, dto);
        redirectAttributes.addFlashAttribute("successMessage", "Savings goal updated.");
        return "redirect:/savings";
    }

    @PostMapping("/{id}/deposit")
    public String deposit(
            Authentication authentication,
            @PathVariable Long id,
            @RequestParam BigDecimal amount,
            @RequestParam(required = false) String note,
            RedirectAttributes redirectAttributes) {

        User user = userService.findByEmail(authentication.getName());
        try {
            savingsGoalService.deposit(user, id, amount, note);
            redirectAttributes.addFlashAttribute("successMessage", "Added funds to savings goal.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/savings";
    }

    @PostMapping("/{id}/withdraw")
    public String withdraw(
            Authentication authentication,
            @PathVariable Long id,
            @RequestParam BigDecimal amount,
            @RequestParam(required = false) String note,
            RedirectAttributes redirectAttributes) {

        User user = userService.findByEmail(authentication.getName());
        try {
            savingsGoalService.withdraw(user, id, amount, note);
            redirectAttributes.addFlashAttribute("successMessage", "Withdrew funds from savings goal.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/savings";
    }

    @PostMapping("/delete/{id}")
    public String delete(Authentication authentication, @PathVariable Long id, RedirectAttributes redirectAttributes) {
        User user = userService.findByEmail(authentication.getName());
        savingsGoalService.delete(user, id);
        redirectAttributes.addFlashAttribute("successMessage", "Savings goal deleted.");
        return "redirect:/savings";
    }
}
