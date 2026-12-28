package com.fintrack.service;

import com.fintrack.dto.TransactionItemDto;
import com.fintrack.model.Expense;
import com.fintrack.model.Income;
import com.fintrack.repository.ExpenseRepository;
import com.fintrack.repository.IncomeRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class TransactionService {

    private final IncomeRepository incomeRepository;
    private final ExpenseRepository expenseRepository;

    public TransactionService(IncomeRepository incomeRepository, ExpenseRepository expenseRepository) {
        this.incomeRepository = incomeRepository;
        this.expenseRepository = expenseRepository;
    }

    public Page<TransactionItemDto> getUnifiedTransactions(
            Long userId,
            String type,
            Long categoryId,
            LocalDate startDate,
            LocalDate endDate,
            String keyword,
            int page,
            int size) {

        List<TransactionItemDto> combined = new ArrayList<>();
        String cleanKeyword = (keyword != null && !keyword.trim().isEmpty())
                ? keyword.trim().toLowerCase() : null;

        if (!"EXPENSE".equalsIgnoreCase(type)) {
            List<Income> incomes = incomeRepository.findFiltered(userId, startDate, endDate, categoryId);
            for (Income i : incomes) {
                if (matchesKeyword(i.getDescription(), i.getCategory().getName(), cleanKeyword)) {
                    TransactionItemDto dto = new TransactionItemDto();
                    dto.setId(i.getId());
                    dto.setType("INCOME");
                    dto.setCategoryId(i.getCategory().getId());
                    dto.setCategoryName(i.getCategory().getName());
                    dto.setCategoryIcon(i.getCategory().getIcon());
                    dto.setDescription(i.getDescription());
                    dto.setAmount(i.getAmount());
                    dto.setDate(i.getIncomeDate());
                    dto.setPaymentMethod("-");
                    combined.add(dto);
                }
            }
        }

        if (!"INCOME".equalsIgnoreCase(type)) {
            List<Expense> expenses = expenseRepository.findFiltered(
                    userId, startDate, endDate, categoryId, cleanKeyword,
                    Sort.by(Sort.Direction.DESC, "expenseDate"));
            for (Expense e : expenses) {
                TransactionItemDto dto = new TransactionItemDto();
                dto.setId(e.getId());
                dto.setType("EXPENSE");
                dto.setCategoryId(e.getCategory().getId());
                dto.setCategoryName(e.getCategory().getName());
                dto.setCategoryIcon(e.getCategory().getIcon());
                dto.setDescription(e.getDescription());
                dto.setAmount(e.getAmount());
                dto.setDate(e.getExpenseDate());
                dto.setPaymentMethod(e.getPaymentMethod().getDisplayName());
                combined.add(dto);
            }
        }

        combined.sort(Comparator.comparing(TransactionItemDto::getDate).reversed()
                .thenComparing(TransactionItemDto::getId, Comparator.reverseOrder()));

        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, size);
        int startIdx = safePage * safeSize;
        if (startIdx >= combined.size()) {
            return new PageImpl<>(List.of(), PageRequest.of(safePage, safeSize), combined.size());
        }
        int endIdx = Math.min(startIdx + safeSize, combined.size());
        return new PageImpl<>(combined.subList(startIdx, endIdx), PageRequest.of(safePage, safeSize), combined.size());
    }

    private boolean matchesKeyword(String description, String categoryName, String keyword) {
        if (keyword == null) return true;
        boolean descMatch = description != null && description.toLowerCase().contains(keyword);
        boolean catMatch = categoryName != null && categoryName.toLowerCase().contains(keyword);
        return descMatch || catMatch;
    }
}
