package com.example.backend.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

import jakarta.annotation.PostConstruct;

/**
 * データベース接続設定の確認用クラス
 * 本番環境でデータベース接続情報が正しく設定されているか確認します
 */
@Configuration
public class DatabaseConfig {

    private static final Logger logger = LoggerFactory.getLogger(DatabaseConfig.class);

    @Value("${spring.datasource.url:}")
    private String datasourceUrl;

    @Value("${spring.datasource.username:}")
    private String datasourceUsername;

    @PostConstruct
    public void logDatabaseConfig() {
        logger.info("=== データベース接続設定 ===");
        
        if (datasourceUrl.contains("postgresql")) {
            logger.info("PostgreSQLデータベースを使用します");
            // パスワードは表示しない
            String safeUrl = datasourceUrl.replaceAll(":[^:@]+@", ":****@");
            logger.info("接続URL: {}", safeUrl);
            logger.info("ユーザー名: {}", datasourceUsername);
        } else if (datasourceUrl.contains("h2")) {
            logger.info("H2データベースを使用します（開発環境用）");
            logger.info("本番環境ではPostgreSQLを使用してください");
        } else {
            logger.warn("データベース接続URLが設定されていません");
        }
        
        logger.info("==========================");
    }
}

