package com.fintrack.controller;

import com.fintrack.model.User;
import com.fintrack.service.AnalyticsService;
import com.fintrack.service.UserService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Map;

@Controller
@RequestMapping("/analytics")
public class AnalyticsController {

    private final AnalyticsService analyticsService;
    private final UserService userService;

    public AnalyticsController(AnalyticsService analyticsService, UserService userService) {
        this.analyticsService = analyticsService;
        this.userService = userService;
    }

    @GetMapping
    public String analytics(
            Authentication authentication,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            Model model) {

        User user = userService.findByEmail(authentication.getName());
        YearMonth current = YearMonth.now();
        LocalDate start = startDate != null ? startDate : current.atDay(1);
        LocalDate end = endDate != null ? endDate : current.atEndOfMonth();

        Map<String, Object> data = analyticsService.getAnalyticsData(user, start, end);
        model.addAllAttributes(data);
        model.addAttribute("startDate", start);
        model.addAttribute("endDate", end);
        model.addAttribute("activePage", "analytics");
        return "analytics/index";
    }

    @GetMapping("/report/pdf")
    public ResponseEntity<byte[]> downloadPdf(
            Authentication authentication,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {

        User user = userService.findByEmail(authentication.getName());
        YearMonth current = YearMonth.now();
        LocalDate start = startDate != null ? startDate : current.atDay(1);
        LocalDate end = endDate != null ? endDate : current.atEndOfMonth();

        byte[] pdfBytes = analyticsService.generatePdfReport(user, start, end);
        String filename = "FinTrack_Report_" + start + "_to_" + end + ".pdf";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdfBytes);
    }
}
