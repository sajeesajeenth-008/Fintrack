package com.fintrack.controller;

import com.fintrack.model.User;
import com.fintrack.service.AiAssistantService;
import com.fintrack.service.UserService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
@RequestMapping("/assistant")
public class AssistantController {

    private final AiAssistantService aiAssistantService;
    private final UserService userService;

    public AssistantController(AiAssistantService aiAssistantService, UserService userService) {
        this.aiAssistantService = aiAssistantService;
        this.userService = userService;
    }

    @GetMapping
    public String assistantPage(Authentication authentication, Model model) {
        User user = userService.findByEmail(authentication.getName());
        model.addAttribute("insights", aiAssistantService.generateInsights(user));
        model.addAttribute("activePage", "assistant");
        return "assistant/index";
    }

    @PostMapping("/ask")
    public String ask(
            Authentication authentication,
            @RequestParam String question,
            Model model) {
        User user = userService.findByEmail(authentication.getName());
        model.addAttribute("insights", aiAssistantService.generateInsights(user));
        model.addAttribute("question", question);
        model.addAttribute("answer", aiAssistantService.answerQuestion(user, question));
        model.addAttribute("activePage", "assistant");
        return "assistant/index";
    }
}
