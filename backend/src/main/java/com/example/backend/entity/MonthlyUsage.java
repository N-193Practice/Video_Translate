package com.example.backend.entity;

import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

/**
 * 月次使用量を管理するエンティティ
 */
@Entity
@Table(name = "monthly_usage")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MonthlyUsage {
    
    @Id
    private String month; // yyyy-MM形式（例: "2024-01"）
    
    @Column(nullable = false)
    private long usedTokens; // 使用済みトークン数
    
    public MonthlyUsage(String month) {
        this.month = month;
        this.usedTokens = 0;
    }
    
    public void addTokens(long tokens) {
        this.usedTokens += tokens;
    }
}

