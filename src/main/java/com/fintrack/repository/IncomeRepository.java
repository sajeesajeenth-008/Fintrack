package com.fintrack.repository;

import com.fintrack.model.Income;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface IncomeRepository extends JpaRepository<Income, Long> {

    List<Income> findByUserIdOrderByIncomeDateDescCreatedAtDesc(Long userId);

    Optional<Income> findByIdAndUserId(Long id, Long userId);

    @Query("SELECT i FROM Income i WHERE i.user.id = :userId " +
           "AND (:startDate IS NULL OR i.incomeDate >= :startDate) " +
           "AND (:endDate IS NULL OR i.incomeDate <= :endDate) " +
           "AND (:categoryId IS NULL OR i.category.id = :categoryId) " +
           "ORDER BY i.incomeDate DESC, i.createdAt DESC")
    List<Income> findFiltered(
            @Param("userId") Long userId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("categoryId") Long categoryId);

    @Query("SELECT COALESCE(SUM(i.amount), 0) FROM Income i WHERE i.user.id = :userId")
    BigDecimal sumTotalByUserId(@Param("userId") Long userId);

    @Query("SELECT COALESCE(SUM(i.amount), 0) FROM Income i WHERE i.user.id = :userId " +
           "AND i.incomeDate >= :startDate AND i.incomeDate <= :endDate")
    BigDecimal sumByUserIdAndDateRange(
            @Param("userId") Long userId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate);
}
