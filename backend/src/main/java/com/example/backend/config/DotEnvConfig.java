package com.example.backend.config;

import io.github.cdimascio.dotenv.Dotenv;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;

@Configuration
@Order(Ordered.HIGHEST_PRECEDENCE)
public class DotEnvConfig {
    
    private static final Logger logger = LoggerFactory.getLogger(DotEnvConfig.class);
    private static boolean loaded = false;
    
    static {
        // 静的初期化ブロックで.envファイルを読み込む（最も早いタイミング）
        loadDotEnvStatic();
    }
    
    private static void loadDotEnvStatic() {
        if (loaded) {
            return;
        }
        try {
            Dotenv dotenv = Dotenv.configure()
                .ignoreIfMalformed()
                .ignoreIfMissing()
                .load();
            
            dotenv.entries().forEach(entry -> {
                String key = entry.getKey();
                String value = entry.getValue();
                
                if (System.getProperty(key) == null) {
                    System.setProperty(key, value);
                }
            });
            
            loaded = true;
            logger.info("✅ .envファイルを静的初期化で読み込みました");
        } catch (RuntimeException e) {
            logger.warn("⚠️ .envファイルの静的読み込みに失敗: {}", e.getMessage());
        }
    }
    
    @PostConstruct
    public void loadDotEnv() {
        try {
            // 静的初期化で既に読み込まれている場合は再読み込みしない
            if (loaded) {
                // APIキーの設定状況を確認
                String geminiKey = System.getProperty("GEMINI_API_KEY");
                
                if (geminiKey != null && !geminiKey.isEmpty()) {
                    logger.info("✅ GEMINI_API_KEYが設定されています（長さ: {} 文字）", geminiKey.length());
                } else {
                    logger.warn("⚠️ GEMINI_API_KEYが設定されていません");
                }
                
                return;
            }
            
            // 静的初期化が失敗した場合のフォールバック
            Dotenv dotenv = Dotenv.configure()
                .ignoreIfMalformed()
                .ignoreIfMissing()
                .load();
            
            dotenv.entries().forEach(entry -> {
                String key = entry.getKey();
                String value = entry.getValue();
                
                if (System.getProperty(key) == null) {
                    System.setProperty(key, value);
                    logger.debug("環境変数を設定: {} (長さ: {} 文字)", key, value != null ? value.length() : 0);
                }
            });
            
            loaded = true;
            logger.info("✅ .envファイルを読み込みました（@PostConstruct）");
        } catch (RuntimeException e) {
            logger.warn("⚠️ .envファイルの読み込みに失敗しました: {}", e.getMessage());
        }
    }
}

