package com.fintrack.controller;

import com.fintrack.model.User;
import com.fintrack.service.DashboardService;
import com.fintrack.service.UserService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;
import java.time.Month;
import java.time.format.TextStyle;
import java.util.Locale;
import java.util.Map;

@Controller
public class DashboardController {

    private final DashboardService dashboardService;
    private final UserService userService;

    public DashboardController(DashboardService dashboardService, UserService userService) {
        this.dashboardService = dashboardService;
        this.userService = userService;
    }

    @GetMapping("/dashboard")
    public String dashboard(
            Authentication authentication,
            @RequestParam(required = false) Integer month,
            @RequestParam(required = false) Integer year,
            Model model) {

        User user = userService.findByEmail(authentication.getName());
        LocalDate now = LocalDate.now();
        int selectedMonth = (month != null && month >= 1 && month <= 12) ? month : now.getMonthValue();
        int selectedYear = (year != null && year >= 2000 && year <= 2100) ? year : now.getYear();

        Map<String, Object> data = dashboardService.getDashboardData(user, selectedMonth, selectedYear);
        model.addAllAttributes(data);
        model.addAttribute("selectedMonth", selectedMonth);
        model.addAttribute("selectedYear", selectedYear);
        model.addAttribute("selectedMonthName",
                Month.of(selectedMonth).getDisplayName(TextStyle.FULL, Locale.ENGLISH));
        model.addAttribute("activePage", "dashboard");
        return "dashboard/index";
    }
}
