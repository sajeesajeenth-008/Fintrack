package com.fintrack.service;

import com.fintrack.dto.IncomeFormDto;
import com.fintrack.model.Category;
import com.fintrack.model.CategoryType;
import com.fintrack.model.Income;
import com.fintrack.model.User;
import com.fintrack.repository.CategoryRepository;
import com.fintrack.repository.IncomeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Service
public class IncomeService {

    private final IncomeRepository incomeRepository;
    private final CategoryRepository categoryRepository;

    public IncomeService(IncomeRepository incomeRepository, CategoryRepository categoryRepository) {
        this.incomeRepository = incomeRepository;
        this.categoryRepository = categoryRepository;
    }

    public List<Income> getFiltered(Long userId, LocalDate startDate, LocalDate endDate, Long categoryId) {
        return incomeRepository.findFiltered(userId, startDate, endDate, categoryId);
    }

    public Income getOwnedIncome(User user, Long id) {
        return incomeRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new IllegalArgumentException("Income record not found or access denied."));
    }

    @Transactional
    public Income create(User user, IncomeFormDto dto) {
        Category category = categoryRepository.findById(dto.getCategoryId())
                .filter(c -> c.getType() == CategoryType.INCOME)
                .orElseThrow(() -> new IllegalArgumentException("Invalid income category."));

        Income income = new Income();
        income.setUser(user);
        income.setCategory(category);
        income.setAmount(dto.getAmount());
        income.setDescription(dto.getDescription() != null ? dto.getDescription().trim() : null);
        income.setIncomeDate(dto.getIncomeDate());
        return incomeRepository.save(income);
    }

    @Transactional
    public Income update(User user, Long id, IncomeFormDto dto) {
        Income income = getOwnedIncome(user, id);
        Category category = categoryRepository.findById(dto.getCategoryId())
                .filter(c -> c.getType() == CategoryType.INCOME)
                .orElseThrow(() -> new IllegalArgumentException("Invalid income category."));

        income.setCategory(category);
        income.setAmount(dto.getAmount());
        income.setDescription(dto.getDescription() != null ? dto.getDescription().trim() : null);
        income.setIncomeDate(dto.getIncomeDate());
        return incomeRepository.save(income);
    }

    @Transactional
    public void delete(User user, Long id) {
        Income income = getOwnedIncome(user, id);
        incomeRepository.delete(income);
    }

    public BigDecimal sumList(List<Income> list) {
        return list.stream().map(Income::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
