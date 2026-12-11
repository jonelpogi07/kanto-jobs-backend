package com.kanto_jobs.kanto_jobs.repository;

import com.kanto_jobs.kanto_jobs.domain.GigCoinTransaction;
import com.kanto_jobs.kanto_jobs.domain.TransactionType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface GigCoinTransactionRepository extends JpaRepository<GigCoinTransaction, Long> {
    List<GigCoinTransaction> findByUserIdOrderByCreatedAtAsc(Long userId);

    /** Total Gig Coins taken by one kind of deduction, as a positive number. */
    @Query("SELECT COALESCE(SUM(-t.amount), 0) FROM GigCoinTransaction t WHERE t.type = :type AND t.amount < 0")
    Long sumChargedByType(@Param("type") TransactionType type);
}
