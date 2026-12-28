package com.fintrack;

import com.fintrack.dto.*;
import com.fintrack.model.*;
import com.fintrack.repository.CategoryRepository;
import com.fintrack.repository.NotificationRepository;
import com.fintrack.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class FinTrackIntegrationTests {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserService userService;
    @Autowired private IncomeService incomeService;
    @Autowired private ExpenseService expenseService;
    @Autowired private BudgetService budgetService;
    @Autowired private SavingsGoalService savingsGoalService;
    @Autowired private DashboardService dashboardService;
    @Autowired private CategoryRepository categoryRepository;
    @Autowired private NotificationRepository notificationRepository;

    private User alice;
    private User bob;
    private Category salaryCategory;
    private Category foodCategory;

    @BeforeEach
    void setUp() {
        alice = registerUser("Alice Perera", "alice@fintrack.lk", "Password123!");
        bob = registerUser("Bob Silva", "bob@fintrack.lk", "Password123!");

        salaryCategory = categoryRepository.findByNameAndTypeAndUserIsNull("Salary", CategoryType.INCOME)
                .orElseThrow();
        foodCategory = categoryRepository.findByNameAndTypeAndUserIsNull("Food", CategoryType.EXPENSE)
                .orElseThrow();
    }

    private User registerUser(String name, String email, String password) {
        RegistrationDto dto = new RegistrationDto();
        dto.setFullName(name);
        dto.setEmail(email);
        dto.setPassword(password);
        dto.setConfirmPassword(password);
        dto.setTermsAccepted(true);
        return userService.register(dto);
    }

    @Test
    void unauthorizedUserIsRedirectedToLogin() throws Exception {
        mockMvc.perform(get("/dashboard"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    void registrationAndLoginFlowWorks() throws Exception {
        mockMvc.perform(post("/register")
                        .with(csrf())
                        .param("fullName", "New User")
                        .param("email", "newuser@fintrack.lk")
                        .param("password", "SecretPass123")
                        .param("confirmPassword", "SecretPass123")
                        .param("termsAccepted", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        mockMvc.perform(post("/login")
                        .with(csrf())
                        .param("email", "newuser@fintrack.lk")
                        .param("password", "SecretPass123"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/dashboard"));
    }

    @Test
    void authenticatedUserCanAccessDashboard() throws Exception {
        mockMvc.perform(get("/dashboard").with(user(alice.getEmail())))
                .andExpect(status().isOk())
                .andExpect(view().name("dashboard/index"));
    }

    @Test
    void incomeExpenseAndDashboardCalculationsAreAccurate() {
        IncomeFormDto incDto = new IncomeFormDto();
        incDto.setAmount(new BigDecimal("100000.00"));
        incDto.setCategoryId(salaryCategory.getId());
        incDto.setDescription("Monthly Salary");
        incDto.setIncomeDate(LocalDate.now());
        incomeService.create(alice, incDto);

        ExpenseFormDto expDto = new ExpenseFormDto();
        expDto.setAmount(new BigDecimal("15000.50"));
        expDto.setCategoryId(foodCategory.getId());
        expDto.setPaymentMethod(PaymentMethod.DEBIT_CARD);
        expDto.setDescription("Groceries");
        expDto.setExpenseDate(LocalDate.now());
        Expense savedExp = expenseService.create(alice, expDto);

        // Edit expense
        expDto.setAmount(new BigDecimal("20000.00"));
        expenseService.update(alice, savedExp.getId(), expDto);

        Map<String, Object> dash = dashboardService.getDashboardData(
                alice, LocalDate.now().getMonthValue(), LocalDate.now().getYear());

        assertEquals(0, new BigDecimal("100000.00").compareTo((BigDecimal) dash.get("totalIncome")));
        assertEquals(0, new BigDecimal("20000.00").compareTo((BigDecimal) dash.get("totalExpenses")));
        assertEquals(0, new BigDecimal("80000.00").compareTo((BigDecimal) dash.get("availableBalance")));

        // Delete expense
        expenseService.delete(alice, savedExp.getId());
        Map<String, Object> dashAfterDelete = dashboardService.getDashboardData(
                alice, LocalDate.now().getMonthValue(), LocalDate.now().getYear());
        assertEquals(0, BigDecimal.ZERO.compareTo((BigDecimal) dashAfterDelete.get("totalExpenses")));
    }

    @Test
    void userCannotAccessOrDeleteAnotherUsersRecords() {
        ExpenseFormDto expDto = new ExpenseFormDto();
        expDto.setAmount(new BigDecimal("5000.00"));
        expDto.setCategoryId(foodCategory.getId());
        expDto.setPaymentMethod(PaymentMethod.CASH);
        expDto.setExpenseDate(LocalDate.now());
        Expense aliceExpense = expenseService.create(alice, expDto);

        assertThrows(IllegalArgumentException.class, () -> expenseService.getOwnedExpense(bob, aliceExpense.getId()));
        assertThrows(IllegalArgumentException.class, () -> expenseService.delete(bob, aliceExpense.getId()));
    }

    @Test
    void budgetThresholdNotificationsFireWithoutDuplicatesAndHandleZeroBudget() {
        // Zero-value budget edge case
        assertEquals(0.0, budgetService.calculateUsagePercentage(BigDecimal.ZERO, BigDecimal.ZERO));
        assertEquals(100.0, budgetService.calculateUsagePercentage(new BigDecimal("500.00"), BigDecimal.ZERO));

        BudgetFormDto bDto = new BudgetFormDto();
        bDto.setCategoryId(foodCategory.getId());
        bDto.setAmount(new BigDecimal("10000.00"));
        bDto.setBudgetMonth(LocalDate.now().getMonthValue());
        bDto.setBudgetYear(LocalDate.now().getYear());
        budgetService.createOrUpdate(alice, bDto, null);

        // Spend 5,500 (55% -> triggers 50% notification once)
        ExpenseFormDto e1 = new ExpenseFormDto();
        e1.setAmount(new BigDecimal("5500.00"));
        e1.setCategoryId(foodCategory.getId());
        e1.setPaymentMethod(PaymentMethod.CASH);
        e1.setExpenseDate(LocalDate.now());
        expenseService.create(alice, e1);

        // Spend another 500 (60% -> should NOT duplicate 50% notification)
        ExpenseFormDto e2 = new ExpenseFormDto();
        e2.setAmount(new BigDecimal("500.00"));
        e2.setCategoryId(foodCategory.getId());
        e2.setPaymentMethod(PaymentMethod.CASH);
        e2.setExpenseDate(LocalDate.now());
        expenseService.create(alice, e2);

        List<Notification> notifications = notificationRepository.findByUserIdOrderByCreatedAtDesc(alice.getId());
        assertEquals(1, notifications.size());
        assertEquals(NotificationType.BUDGET_INFO, notifications.get(0).getNotificationType());
    }

    @Test
    void savingsGoalDepositWithdrawAndCompletionWork() {
        SavingsGoalFormDto gDto = new SavingsGoalFormDto();
        gDto.setGoalName("KTM Duke 160");
        gDto.setTargetAmount(new BigDecimal("1000000.00"));
        gDto.setCurrentAmount(new BigDecimal("100000.00"));
        gDto.setTargetDate(LocalDate.now().plusMonths(10));
        SavingsGoal goal = savingsGoalService.create(alice, gDto);

        savingsGoalService.deposit(alice, goal.getId(), new BigDecimal("50000.00"), "Bonus");
        savingsGoalService.withdraw(alice, goal.getId(), new BigDecimal("25000.00"), "Emergency");

        SavingsGoalProgressDto progress = savingsGoalService.getAllWithProgress(alice.getId()).get(0);
        assertEquals(0, new BigDecimal("125000.00").compareTo(progress.getCurrentAmount()));
        assertEquals(0, new BigDecimal("875000.00").compareTo(progress.getRemainingAmount()));
        assertEquals(12.5, progress.getProgressPercentage());

        // Overdraft guard
        assertThrows(IllegalArgumentException.class,
                () -> savingsGoalService.withdraw(alice, goal.getId(), new BigDecimal("999999.00"), "Too much"));
    }

    @Test
    void dateFilteringReturnsOnlyMatchingRecords() {
        LocalDate today = LocalDate.now();
        IncomeFormDto oldInc = new IncomeFormDto();
        oldInc.setAmount(new BigDecimal("10000.00"));
        oldInc.setCategoryId(salaryCategory.getId());
        oldInc.setIncomeDate(today.minusMonths(2));
        incomeService.create(alice, oldInc);

        IncomeFormDto recentInc = new IncomeFormDto();
        recentInc.setAmount(new BigDecimal("25000.00"));
        recentInc.setCategoryId(salaryCategory.getId());
        recentInc.setIncomeDate(today);
        incomeService.create(alice, recentInc);

        List<Income> filtered = incomeService.getFiltered(alice.getId(), today.minusDays(5), today, null);
        assertEquals(1, filtered.size());
        assertEquals(0, new BigDecimal("25000.00").compareTo(filtered.get(0).getAmount()));
    }
}
