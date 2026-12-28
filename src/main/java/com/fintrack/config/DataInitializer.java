package com.fintrack.config;

import com.fintrack.model.Category;
import com.fintrack.model.CategoryType;
import com.fintrack.repository.CategoryRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import java.util.List;

@Component
public class DataInitializer implements CommandLineRunner {

    private final CategoryRepository categoryRepository;

    public DataInitializer(CategoryRepository categoryRepository) {
        this.categoryRepository = categoryRepository;
    }

    @Override
    public void run(String... args) {
        List<Category> defaults = List.of(
                // Income Categories
                new Category("Monthly Allowance", CategoryType.INCOME, "bi-wallet2", true),
                new Category("Salary", CategoryType.INCOME, "bi-briefcase", true),
                new Category("Freelance Income", CategoryType.INCOME, "bi-laptop", true),
                new Category("Business Income", CategoryType.INCOME, "bi-building", true),
                new Category("Investments", CategoryType.INCOME, "bi-graph-up-arrow", true),
                new Category("Other Income", CategoryType.INCOME, "bi-cash-coin", true),
                // Expense Categories
                new Category("Food", CategoryType.EXPENSE, "bi-cup-hot", true),
                new Category("Transportation", CategoryType.EXPENSE, "bi-car-front", true),
                new Category("Education", CategoryType.EXPENSE, "bi-book", true),
                new Category("Accommodation", CategoryType.EXPENSE, "bi-house-door", true),
                new Category("Gym and Fitness", CategoryType.EXPENSE, "bi-heart-pulse", true),
                new Category("Shopping", CategoryType.EXPENSE, "bi-bag", true),
                new Category("Entertainment", CategoryType.EXPENSE, "bi-film", true),
                new Category("Healthcare", CategoryType.EXPENSE, "bi-hospital", true),
                new Category("Mobile and Internet", CategoryType.EXPENSE, "bi-wifi", true),
                new Category("Bills and Utilities", CategoryType.EXPENSE, "bi-lightning-charge", true),
                new Category("Other Expenses", CategoryType.EXPENSE, "bi-three-dots", true)
        );

        for (Category cat : defaults) {
            if (categoryRepository.findByNameAndTypeAndUserIsNull(cat.getName(), cat.getType()).isEmpty()) {
                categoryRepository.save(cat);
            }
        }
    }
}
