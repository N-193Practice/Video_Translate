package com.example.backend.service;

import com.example.backend.entity.MonthlyUsage;
import com.example.backend.repository.MonthlyUsageRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.YearMonth;

/**
 * 月次使用量を管理するサービス
 * 500円の課金制限を超えないように制御
 */
@Service
@Transactional
public class MonthlyUsageService {
    
    private static final Logger logger = LoggerFactory.getLogger(MonthlyUsageService.class);
    
    // 500円 ≒ 8,000,000 tokens（安全側）
    // Gemini 2.0 Flash の価格: 入力 $0.075/1M tokens, 出力 $0.30/1M tokens
    // 平均的な使用（入力:出力 = 1:1）と仮定すると、約 $0.1875/1M tokens
    // 500円 ≈ $3.3 → 約 17.6M tokens（安全側で 8M tokens に設定）
    @Value("${app.gemini.monthly-token-limit:8000000}")
    private long monthlyTokenLimit;
    
    // 80%到達で警告（オプション）
    @Value("${app.gemini.monthly-warning-threshold:0.8}")
    private double warningThreshold;
    
    private final MonthlyUsageRepository repository;
    
    public MonthlyUsageService(MonthlyUsageRepository repository) {
        this.repository = repository;
    }
    
    /**
     * 月次制限をチェックして、トークン数を消費
     * @param estimatedTokens 推定トークン数
     * @throws ResponseStatusException 制限に達した場合
     */
    public void checkAndConsume(long estimatedTokens) {
        String month = YearMonth.now().toString(); // yyyy-MM
        
        MonthlyUsage usage = repository.findById(month)
                .orElseGet(() -> {
                    MonthlyUsage newUsage = new MonthlyUsage(month);
                    repository.save(newUsage);
                    logger.info("新しい月次使用量レコードを作成: {}", month);
                    return newUsage;
                });
        
        long currentUsage = usage.getUsedTokens();
        long newUsage = currentUsage + estimatedTokens;
        
        // 80%到達で警告ログ
        if (currentUsage < monthlyTokenLimit * warningThreshold && 
            newUsage >= monthlyTokenLimit * warningThreshold) {
            logger.warn("⚠️ 月次使用量が80%に達しました: {}/{} tokens ({})", 
                newUsage, monthlyTokenLimit, month);
        }
        
        // 制限チェック
        if (newUsage > monthlyTokenLimit) {
            logger.error("❌ 月次使用量が上限を超えました: {}/{} tokens ({})", 
                newUsage, monthlyTokenLimit, month);
            throw new ResponseStatusException(
                HttpStatus.SERVICE_UNAVAILABLE,
                "今月のGemini利用上限（500円相当）に達しました。来月までお待ちいただくか、有料プランへのアップグレードを検討してください。"
            );
        }
        
        // トークン数を追加
        usage.addTokens(estimatedTokens);
        repository.save(usage);
        
        logger.info("✅ トークン消費: {} tokens, 月次使用量: {}/{} tokens ({})", 
            estimatedTokens, newUsage, monthlyTokenLimit, month);
    }
    
    /**
     * 現在の月次使用量を取得
     * @return 使用済みトークン数
     */
    public long getCurrentUsage() {
        String month = YearMonth.now().toString();
        return repository.findById(month)
                .map(MonthlyUsage::getUsedTokens)
                .orElse(0L);
    }
    
    /**
     * 現在の月次使用率を取得（0.0 - 1.0）
     * @return 使用率
     */
    public double getCurrentUsageRate() {
        long currentUsage = getCurrentUsage();
        return (double) currentUsage / monthlyTokenLimit;
    }
}

