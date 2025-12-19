package com.example.backend.repository;

import com.example.backend.entity.MonthlyUsage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface MonthlyUsageRepository extends JpaRepository<MonthlyUsage, String> {
}

