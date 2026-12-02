package com.kanto_jobs.kanto_jobs.repository;

import com.kanto_jobs.kanto_jobs.domain.GigCoinTransaction;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GigCoinTransactionRepository extends JpaRepository<GigCoinTransaction, Long> {
}
