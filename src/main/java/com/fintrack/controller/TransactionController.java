package com.fintrack.controller;

import com.fintrack.dto.TransactionItemDto;
import com.fintrack.model.Category;
import com.fintrack.model.CategoryType;
import com.fintrack.model.User;
import com.fintrack.repository.CategoryRepository;
import com.fintrack.service.TransactionService;
import com.fintrack.service.UserService;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Controller
@RequestMapping("/transactions")
public class TransactionController {

    private final TransactionService transactionService;
    private final CategoryRepository categoryRepository;
    private final UserService userService;

    public TransactionController(TransactionService transactionService,
                                 CategoryRepository categoryRepository,
                                 UserService userService) {
        this.transactionService = transactionService;
        this.categoryRepository = categoryRepository;
        this.userService = userService;
    }

    @GetMapping
    public String list(
            Authentication authentication,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "0") int page,
            Model model) {

        User user = userService.findByEmail(authentication.getName());
        Page<TransactionItemDto> txPage = transactionService.getUnifiedTransactions(
                user.getId(), type, categoryId, startDate, endDate, keyword, page, 12);

        List<Category> allCategories = new ArrayList<>();
        allCategories.addAll(categoryRepository.findAllForUserByType(user.getId(), CategoryType.INCOME));
        allCategories.addAll(categoryRepository.findAllForUserByType(user.getId(), CategoryType.EXPENSE));

        model.addAttribute("txPage", txPage);
        model.addAttribute("categories", allCategories);
        model.addAttribute("selectedType", type);
        model.addAttribute("selectedCategoryId", categoryId);
        model.addAttribute("startDate", startDate);
        model.addAttribute("endDate", endDate);
        model.addAttribute("keyword", keyword);
        model.addAttribute("activePage", "transactions");
        return "transactions/list";
    }
}
