package com.fintrack.service;

import com.fintrack.dto.SavingsGoalFormDto;
import com.fintrack.dto.SavingsGoalProgressDto;
import com.fintrack.model.*;
import com.fintrack.repository.SavingsGoalRepository;
import com.fintrack.repository.SavingsTransactionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class SavingsGoalService {

    private final SavingsGoalRepository goalRepository;
    private final SavingsTransactionRepository transactionRepository;
    private final NotificationService notificationService;
    private final FormatHelper formatHelper;

    public SavingsGoalService(SavingsGoalRepository goalRepository,
                              SavingsTransactionRepository transactionRepository,
                              NotificationService notificationService,
                              FormatHelper formatHelper) {
        this.goalRepository = goalRepository;
        this.transactionRepository = transactionRepository;
        this.notificationService = notificationService;
        this.formatHelper = formatHelper;
    }

    public List<SavingsGoalProgressDto> getAllWithProgress(Long userId) {
        return goalRepository.findByUserIdOrderByTargetDateAsc(userId)
                .stream()
                .map(this::toProgressDto)
                .toList();
    }

    public SavingsGoal getOwnedGoal(User user, Long goalId) {
        return goalRepository.findByIdAndUserId(goalId, user.getId())
                .orElseThrow(() -> new IllegalArgumentException("Savings goal not found or access denied."));
    }

    public List<SavingsTransaction> getRecentTransactions(Long userId) {
        return transactionRepository.findByUserIdOrderByTransactionDateDescCreatedAtDesc(userId);
    }

    @Transactional
    public SavingsGoal create(User user, SavingsGoalFormDto dto) {
        SavingsGoal goal = new SavingsGoal();
        goal.setUser(user);
        goal.setGoalName(dto.getGoalName().trim());
        goal.setTargetAmount(dto.getTargetAmount());
        BigDecimal initial = dto.getCurrentAmount() != null ? dto.getCurrentAmount() : BigDecimal.ZERO;
        goal.setCurrentAmount(initial);
        goal.setTargetDate(dto.getTargetDate());
        goal.setStatus(initial.compareTo(dto.getTargetAmount()) >= 0
                ? GoalStatus.COMPLETED : GoalStatus.IN_PROGRESS);
        SavingsGoal saved = goalRepository.save(goal);

        if (initial.compareTo(BigDecimal.ZERO) > 0) {
            recordTransaction(user, saved, SavingsTransactionType.DEPOSIT, initial, "Initial savings");
        }
        return saved;
    }

    @Transactional
    public SavingsGoal update(User user, Long goalId, SavingsGoalFormDto dto) {
        SavingsGoal goal = getOwnedGoal(user, goalId);
        goal.setGoalName(dto.getGoalName().trim());
        goal.setTargetAmount(dto.getTargetAmount());
        goal.setTargetDate(dto.getTargetDate());
        goal.setStatus(goal.getCurrentAmount().compareTo(goal.getTargetAmount()) >= 0
                ? GoalStatus.COMPLETED : GoalStatus.IN_PROGRESS);
        return goalRepository.save(goal);
    }

    @Transactional
    public void deposit(User user, Long goalId, BigDecimal amount, String note) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Deposit amount must be greater than zero.");
        }
        SavingsGoal goal = getOwnedGoal(user, goalId);
        BigDecimal newBalance = goal.getCurrentAmount().add(amount);
        goal.setCurrentAmount(newBalance);
        if (newBalance.compareTo(goal.getTargetAmount()) >= 0) {
            goal.setStatus(GoalStatus.COMPLETED);
            if (user.isGoalAlertsEnabled()) {
                notificationService.createIfNotExists(
                        user,
                        "Savings Goal Achieved: " + goal.getGoalName(),
                        "Congratulations! You reached your target of "
                                + formatHelper.money(goal.getTargetAmount(), user.getPreferredCurrency()) + ".",
                        NotificationType.GOAL_ACHIEVED,
                        "GOAL_ACHIEVED_" + goal.getId());
            }
        }
        goalRepository.save(goal);
        recordTransaction(user, goal, SavingsTransactionType.DEPOSIT, amount, note);
    }

    @Transactional
    public void withdraw(User user, Long goalId, BigDecimal amount, String note) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Withdrawal amount must be greater than zero.");
        }
        SavingsGoal goal = getOwnedGoal(user, goalId);
        if (goal.getCurrentAmount().compareTo(amount) < 0) {
            throw new IllegalArgumentException("Insufficient savings in this goal to withdraw.");
        }
        BigDecimal newBalance = goal.getCurrentAmount().subtract(amount);
        goal.setCurrentAmount(newBalance);
        if (newBalance.compareTo(goal.getTargetAmount()) < 0) {
            goal.setStatus(GoalStatus.IN_PROGRESS);
        }
        goalRepository.save(goal);
        recordTransaction(user, goal, SavingsTransactionType.WITHDRAWAL, amount, note);
    }

    @Transactional
    public void delete(User user, Long goalId) {
        SavingsGoal goal = getOwnedGoal(user, goalId);
        goalRepository.delete(goal);
    }

    private void recordTransaction(User user, SavingsGoal goal, SavingsTransactionType type,
                                   BigDecimal amount, String note) {
        SavingsTransaction tx = new SavingsTransaction();
        tx.setUser(user);
        tx.setSavingsGoal(goal);
        tx.setTransactionType(type);
        tx.setAmount(amount);
        tx.setNote(note != null && !note.isBlank() ? note.trim() : type.getDisplayName());
        tx.setTransactionDate(LocalDate.now());
        transactionRepository.save(tx);
    }

    public SavingsGoalProgressDto toProgressDto(SavingsGoal g) {
        BigDecimal remaining = g.getTargetAmount().subtract(g.getCurrentAmount());
        if (remaining.compareTo(BigDecimal.ZERO) < 0) {
            remaining = BigDecimal.ZERO;
        }

        double pct = 0.0;
        if (g.getTargetAmount().compareTo(BigDecimal.ZERO) > 0) {
            pct = g.getCurrentAmount()
                    .multiply(BigDecimal.valueOf(100))
                    .divide(g.getTargetAmount(), 2, RoundingMode.HALF_UP)
                    .doubleValue();
        }

        long monthsRemaining = Math.max(1, ChronoUnit.MONTHS.between(
                LocalDate.now().withDayOfMonth(1),
                g.getTargetDate().withDayOfMonth(1)));
        BigDecimal suggestedMonthly = remaining.compareTo(BigDecimal.ZERO) == 0
                ? BigDecimal.ZERO
                : remaining.divide(BigDecimal.valueOf(monthsRemaining), 2, RoundingMode.CEILING);

        LocalDate estimatedDate = remaining.compareTo(BigDecimal.ZERO) == 0
                ? LocalDate.now()
                : g.getTargetDate();

        SavingsGoalProgressDto dto = new SavingsGoalProgressDto();
        dto.setId(g.getId());
        dto.setGoalName(g.getGoalName());
        dto.setTargetAmount(g.getTargetAmount());
        dto.setCurrentAmount(g.getCurrentAmount());
        dto.setRemainingAmount(remaining);
        dto.setProgressPercentage(Math.min(100.0, pct));
        dto.setSuggestedMonthlySavings(suggestedMonthly);
        dto.setTargetDate(g.getTargetDate());
        dto.setEstimatedCompletionDate(estimatedDate);
        dto.setStatus(g.getStatus());
        return dto;
    }
}
