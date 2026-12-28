package com.fintrack.model;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
    name = "budgets",
    uniqueConstraints = @UniqueConstraint(
        name = "uq_budget_user_cat_period",
        columnNames = {"user_id", "category_id", "budget_month", "budget_year"}
    )
)
public class Budget {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @Column(name = "budget_month", nullable = false)
    private int budgetMonth;

    @Column(name = "budget_year", nullable = false)
    private int budgetYear;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(name = "alert_50_sent", nullable = false)
    private boolean alert50Sent = false;

    @Column(name = "alert_80_sent", nullable = false)
    private boolean alert80Sent = false;

    @Column(name = "alert_100_sent", nullable = false)
    private boolean alert100Sent = false;

    @Column(name = "alert_over_sent", nullable = false)
    private boolean alertOverSent = false;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }

    public Category getCategory() { return category; }
    public void setCategory(Category category) { this.category = category; }

    public int getBudgetMonth() { return budgetMonth; }
    public void setBudgetMonth(int budgetMonth) { this.budgetMonth = budgetMonth; }

    public int getBudgetYear() { return budgetYear; }
    public void setBudgetYear(int budgetYear) { this.budgetYear = budgetYear; }

    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }

    public boolean isAlert50Sent() { return alert50Sent; }
    public void setAlert50Sent(boolean alert50Sent) { this.alert50Sent = alert50Sent; }

    public boolean isAlert80Sent() { return alert80Sent; }
    public void setAlert80Sent(boolean alert80Sent) { this.alert80Sent = alert80Sent; }

    public boolean isAlert100Sent() { return alert100Sent; }
    public void setAlert100Sent(boolean alert100Sent) { this.alert100Sent = alert100Sent; }

    public boolean isAlertOverSent() { return alertOverSent; }
    public void setAlertOverSent(boolean alertOverSent) { this.alertOverSent = alertOverSent; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
