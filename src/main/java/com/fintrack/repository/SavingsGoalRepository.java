package com.fintrack.repository;

import com.fintrack.model.SavingsGoal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

public interface SavingsGoalRepository extends JpaRepository<SavingsGoal, Long> {

    List<SavingsGoal> findByUserIdOrderByTargetDateAsc(Long userId);

    Optional<SavingsGoal> findByIdAndUserId(Long id, Long userId);

    @Query("SELECT COALESCE(SUM(g.currentAmount), 0) FROM SavingsGoal g WHERE g.user.id = :userId")
    BigDecimal sumCurrentSavingsByUserId(@Param("userId") Long userId);
}
