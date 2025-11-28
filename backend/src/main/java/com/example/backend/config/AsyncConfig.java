package com.example.backend.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

/**
 * 非同期処理の設定
 * メモリ使用量を制限するため、同時実行数を制限
 */
@Configuration
@EnableAsync
public class AsyncConfig {
    
    /**
     * 動画処理用のスレッドプール
     * 同時実行数を2に制限してメモリ使用量を抑制
     */
    @Bean(name = "taskExecutor")
    public Executor taskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        // コアスレッド数（常に保持するスレッド数）
        executor.setCorePoolSize(1);
        // 最大スレッド数（同時実行数の上限）
        executor.setMaxPoolSize(2);
        // キューサイズ（待機中のタスク数）
        executor.setQueueCapacity(10);
        // スレッド名のプレフィックス
        executor.setThreadNamePrefix("video-processing-");
        // アイドルスレッドの保持時間（秒）
        executor.setKeepAliveSeconds(60);
        // シャットダウン時の待機ポリシー
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(60);
        executor.initialize();
        return executor;
    }
}

