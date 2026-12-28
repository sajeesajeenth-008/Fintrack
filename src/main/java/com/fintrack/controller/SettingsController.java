package com.fintrack.controller;

import com.fintrack.model.User;
import com.fintrack.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/settings")
public class SettingsController {

    private final UserService userService;

    public SettingsController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public String settingsPage(Authentication authentication, Model model) {
        User user = userService.findByEmail(authentication.getName());
        model.addAttribute("user", user);
        model.addAttribute("activePage", "settings");
        return "settings/index";
    }

    @PostMapping("/profile")
    public String updateProfile(
            Authentication authentication,
            @RequestParam String fullName,
            @RequestParam(defaultValue = "LKR") String preferredCurrency,
            @RequestParam(defaultValue = "yyyy-MM-dd") String preferredDateFormat,
            @RequestParam(defaultValue = "light") String theme,
            @RequestParam(defaultValue = "false") boolean budgetAlertsEnabled,
            @RequestParam(defaultValue = "false") boolean goalAlertsEnabled,
            RedirectAttributes redirectAttributes) {

        User user = userService.findByEmail(authentication.getName());
        try {
            userService.updateProfile(user, fullName, preferredCurrency, preferredDateFormat,
                    theme, budgetAlertsEnabled, goalAlertsEnabled);
            redirectAttributes.addFlashAttribute("successMessage", "Profile and preferences updated.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/settings";
    }

    @PostMapping("/password")
    public String changePassword(
            Authentication authentication,
            @RequestParam String currentPassword,
            @RequestParam String newPassword,
            @RequestParam String confirmPassword,
            RedirectAttributes redirectAttributes) {

        User user = userService.findByEmail(authentication.getName());
        try {
            userService.changePassword(user, currentPassword, newPassword, confirmPassword);
            redirectAttributes.addFlashAttribute("successMessage", "Password updated successfully.");
        } catch (IllegalArgumentException ex) {
            redirectAttributes.addFlashAttribute("errorMessage", ex.getMessage());
        }
        return "redirect:/settings";
    }

    @PostMapping("/delete-account")
    public String deleteAccount(
            Authentication authentication,
            HttpServletRequest request,
            HttpServletResponse response,
            RedirectAttributes redirectAttributes) {

        User user = userService.findByEmail(authentication.getName());
        userService.deleteAccount(user);
        new SecurityContextLogoutHandler().logout(request, response, authentication);
        redirectAttributes.addFlashAttribute("successMessage", "Your account has been permanently deleted.");
        return "redirect:/login";
    }
}
