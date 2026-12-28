package com.fintrack.repository;

import com.fintrack.model.SavingsTransaction;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SavingsTransactionRepository extends JpaRepository<SavingsTransaction, Long> {

    List<SavingsTransaction> findByUserIdOrderByTransactionDateDescCreatedAtDesc(Long userId);

    List<SavingsTransaction> findBySavingsGoalIdAndUserIdOrderByTransactionDateDescCreatedAtDesc(
            Long savingsGoalId, Long userId);
}
