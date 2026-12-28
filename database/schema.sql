-- ============================================================================
-- FinTrack - Smart Personal Finance Management System
-- MySQL 8.0+ Database Schema
-- ============================================================================

CREATE DATABASE IF NOT EXISTS fintrack_db
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE fintrack_db;

-- 1. Users Table
CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    full_name VARCHAR(100) NOT NULL,
    email VARCHAR(150) NOT NULL,
    password_hash VARCHAR(255) NOT NULL,
    preferred_currency VARCHAR(10) NOT NULL DEFAULT 'LKR',
    preferred_date_format VARCHAR(20) NOT NULL DEFAULT 'yyyy-MM-dd',
    theme VARCHAR(20) NOT NULL DEFAULT 'light',
    budget_alerts_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    goal_alerts_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    terms_accepted BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT uq_users_email UNIQUE (email)
) ENGINE=InnoDB;

-- 2. Categories Table (Supports both Income & Expense categories)
CREATE TABLE IF NOT EXISTS categories (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NULL,
    name VARCHAR(80) NOT NULL,
    type ENUM('INCOME', 'EXPENSE') NOT NULL,
    icon VARCHAR(50) NULL,
    is_default BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_categories_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_categories_type (type),
    INDEX idx_categories_user (user_id)
) ENGINE=InnoDB;

-- 3. Income Table
CREATE TABLE IF NOT EXISTS income (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    category_id BIGINT NOT NULL,
    amount DECIMAL(12, 2) NOT NULL,
    description VARCHAR(255) NULL,
    income_date DATE NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT chk_income_amount CHECK (amount > 0),
    CONSTRAINT fk_income_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_income_category FOREIGN KEY (category_id) REFERENCES categories(id) ON DELETE RESTRICT,
    INDEX idx_income_user_date (user_id, income_date),
    INDEX idx_income_user_category (user_id, category_id)
) ENGINE=InnoDB;

-- 4. Expenses Table
CREATE TABLE IF NOT EXISTS expenses (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    category_id BIGINT NOT NULL,
    amount DECIMAL(12, 2) NOT NULL,
    description VARCHAR(255) NULL,
    payment_method ENUM('CASH', 'BANK_TRANSFER', 'DEBIT_CARD', 'CREDIT_CARD', 'DIGITAL_PAYMENT') NOT NULL,
    expense_date DATE NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT chk_expense_amount CHECK (amount > 0),
    CONSTRAINT fk_expenses_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_expenses_category FOREIGN KEY (category_id) REFERENCES categories(id) ON DELETE RESTRICT,
    INDEX idx_expenses_user_date (user_id, expense_date),
    INDEX idx_expenses_user_category (user_id, category_id)
) ENGINE=InnoDB;

-- 5. Budgets Table (Monthly category-specific spending limits + threshold tracking)
CREATE TABLE IF NOT EXISTS budgets (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    category_id BIGINT NOT NULL,
    budget_month TINYINT NOT NULL,
    budget_year SMALLINT NOT NULL,
    amount DECIMAL(12, 2) NOT NULL,
    alert_50_sent BOOLEAN NOT NULL DEFAULT FALSE,
    alert_80_sent BOOLEAN NOT NULL DEFAULT FALSE,
    alert_100_sent BOOLEAN NOT NULL DEFAULT FALSE,
    alert_over_sent BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT chk_budget_month CHECK (budget_month BETWEEN 1 AND 12),
    CONSTRAINT chk_budget_amount CHECK (amount >= 0),
    CONSTRAINT uq_budget_user_cat_period UNIQUE (user_id, category_id, budget_month, budget_year),
    CONSTRAINT fk_budgets_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_budgets_category FOREIGN KEY (category_id) REFERENCES categories(id) ON DELETE RESTRICT,
    INDEX idx_budgets_user_period (user_id, budget_year, budget_month)
) ENGINE=InnoDB;

-- 6. Savings Goals Table
CREATE TABLE IF NOT EXISTS savings_goals (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    goal_name VARCHAR(120) NOT NULL,
    target_amount DECIMAL(12, 2) NOT NULL,
    current_amount DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    target_date DATE NOT NULL,
    status ENUM('IN_PROGRESS', 'COMPLETED', 'CANCELLED') NOT NULL DEFAULT 'IN_PROGRESS',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT chk_goal_target CHECK (target_amount > 0),
    CONSTRAINT chk_goal_current CHECK (current_amount >= 0),
    CONSTRAINT fk_savings_goals_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_savings_goals_user (user_id, status)
) ENGINE=InnoDB;

-- 7. Savings Transactions Table (Deposits & Withdrawals per goal)
CREATE TABLE IF NOT EXISTS savings_transactions (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    savings_goal_id BIGINT NOT NULL,
    transaction_type ENUM('DEPOSIT', 'WITHDRAWAL') NOT NULL,
    amount DECIMAL(12, 2) NOT NULL,
    note VARCHAR(255) NULL,
    transaction_date DATE NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_savings_tx_amount CHECK (amount > 0),
    CONSTRAINT fk_savings_tx_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_savings_tx_goal FOREIGN KEY (savings_goal_id) REFERENCES savings_goals(id) ON DELETE CASCADE,
    INDEX idx_savings_tx_goal_date (savings_goal_id, transaction_date),
    INDEX idx_savings_tx_user (user_id)
) ENGINE=InnoDB;

-- 8. Notifications Table
CREATE TABLE IF NOT EXISTS notifications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(150) NOT NULL,
    message TEXT NOT NULL,
    notification_type ENUM(
        'BUDGET_INFO',
        'BUDGET_WARNING',
        'BUDGET_LIMIT',
        'OVERSPENDING',
        'GOAL_ACHIEVED',
        'GOAL_REMINDER',
        'MONTHLY_SUMMARY'
    ) NOT NULL,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    reference_key VARCHAR(120) NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_notifications_user_read (user_id, is_read, created_at)
) ENGINE=InnoDB;

-- ============================================================================
-- Default Categories Seed Data
-- ============================================================================
INSERT INTO categories (user_id, name, type, icon, is_default)
SELECT NULL, v.name, v.type, v.icon, TRUE
FROM (
    -- Income Categories
    SELECT 'Monthly Allowance' AS name, 'INCOME' AS type, 'bi-wallet2' AS icon UNION ALL
    SELECT 'Salary', 'INCOME', 'bi-briefcase' UNION ALL
    SELECT 'Freelance Income', 'INCOME', 'bi-laptop' UNION ALL
    SELECT 'Business Income', 'INCOME', 'bi-building' UNION ALL
    SELECT 'Investments', 'INCOME', 'bi-graph-up-arrow' UNION ALL
    SELECT 'Other Income', 'INCOME', 'bi-cash-coin' UNION ALL
    -- Expense Categories
    SELECT 'Food', 'EXPENSE', 'bi-cup-hot' UNION ALL
    SELECT 'Transportation', 'EXPENSE', 'bi-car-front' UNION ALL
    SELECT 'Education', 'EXPENSE', 'bi-book' UNION ALL
    SELECT 'Accommodation', 'EXPENSE', 'bi-house-door' UNION ALL
    SELECT 'Gym and Fitness', 'EXPENSE', 'bi-heart-pulse' UNION ALL
    SELECT 'Shopping', 'EXPENSE', 'bi-bag' UNION ALL
    SELECT 'Entertainment', 'EXPENSE', 'bi-film' UNION ALL
    SELECT 'Healthcare', 'EXPENSE', 'bi-hospital' UNION ALL
    SELECT 'Mobile and Internet', 'EXPENSE', 'bi-wifi' UNION ALL
    SELECT 'Bills and Utilities', 'EXPENSE', 'bi-lightning-charge' UNION ALL
    SELECT 'Other Expenses', 'EXPENSE', 'bi-three-dots'
) AS v
WHERE NOT EXISTS (
    SELECT 1 FROM categories c
    WHERE c.user_id IS NULL AND c.name = v.name AND c.type = v.type
);
