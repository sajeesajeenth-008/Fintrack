package com.fintrack.controller;

import com.fintrack.model.User;
import com.fintrack.service.NotificationService;
import com.fintrack.service.UserService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/notifications")
public class NotificationController {

    private final NotificationService notificationService;
    private final UserService userService;

    public NotificationController(NotificationService notificationService, UserService userService) {
        this.notificationService = notificationService;
        this.userService = userService;
    }

    @GetMapping
    public String list(Authentication authentication, Model model) {
        User user = userService.findByEmail(authentication.getName());
        model.addAttribute("notifications", notificationService.getAllForUser(user.getId()));
        model.addAttribute("activePage", "notifications");
        return "notifications/list";
    }

    @PostMapping("/{id}/read")
    public String markRead(Authentication authentication, @PathVariable Long id) {
        User user = userService.findByEmail(authentication.getName());
        notificationService.markAsRead(id, user.getId());
        return "redirect:/notifications";
    }

    @PostMapping("/read-all")
    public String markAllRead(Authentication authentication) {
        User user = userService.findByEmail(authentication.getName());
        notificationService.markAllAsRead(user.getId());
        return "redirect:/notifications";
    }
}
