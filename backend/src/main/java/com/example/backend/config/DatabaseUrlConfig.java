package com.example.backend.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;

import jakarta.annotation.PostConstruct;
import java.net.URI;
import java.net.URISyntaxException;

/**
 * DATABASE_URL環境変数をJDBC形式に変換する設定クラス
 * Renderなどのプラットフォームが提供するpostgresql://形式のURLを
 * jdbc:postgresql://形式に変換します
 * 
 * 静的初期化ブロックを使用して、Spring Bootの設定読み込みより前に
 * 変換を実行します
 */
@Configuration
@Order(Ordered.HIGHEST_PRECEDENCE)
public class DatabaseUrlConfig {

    private static final Logger logger = LoggerFactory.getLogger(DatabaseUrlConfig.class);
    private static boolean converted = false;

    static {
        // 静的初期化ブロックでDATABASE_URLを変換
        convertDatabaseUrlStatic();
    }

    private static void convertDatabaseUrlStatic() {
        if (converted) {
            return;
        }
        
        String databaseUrl = System.getenv("DATABASE_URL");
        
        if (databaseUrl != null && !databaseUrl.isEmpty()) {
            try {
                // postgresql://user:password@host:port/dbname 形式を解析
                if (databaseUrl.startsWith("postgresql://") || databaseUrl.startsWith("postgres://")) {
                    // URIとして解析（スキームをhttpに置き換えて解析）
                    String uriString = databaseUrl.replaceFirst("^postgresql://", "http://")
                                                  .replaceFirst("^postgres://", "http://");
                    URI uri = new URI(uriString);
                    
                    // ユーザー情報を取得
                    String userInfo = uri.getUserInfo();
                    String username = null;
                    String password = null;
                    
                    if (userInfo != null && userInfo.contains(":")) {
                        String[] parts = userInfo.split(":", 2);
                        username = parts[0];
                        password = parts.length > 1 ? parts[1] : "";
                    } else if (userInfo != null) {
                        username = userInfo;
                    }
                    
                    // JDBC URLを構築
                    String host = uri.getHost();
                    int port = uri.getPort() > 0 ? uri.getPort() : 5432;
                    String database = uri.getPath();
                    if (database != null && database.startsWith("/")) {
                        database = database.substring(1);
                    }
                    
                    // クエリパラメータ（SSL設定など）を取得
                    String query = uri.getQuery();
                    String jdbcUrl = String.format("jdbc:postgresql://%s:%d/%s", host, port, database);
                    if (query != null && !query.isEmpty()) {
                        jdbcUrl += "?" + query;
                    }
                    
                    // システムプロパティに設定（application-prod.propertiesより優先される）
                    System.setProperty("spring.datasource.url", jdbcUrl);
                    
                    if (username != null) {
                        System.setProperty("spring.datasource.username", username);
                    }
                    
                    if (password != null) {
                        System.setProperty("spring.datasource.password", password);
                    }
                    
                    converted = true;
                    logger.info("DATABASE_URLをJDBC形式に変換しました（静的初期化）");
                    logger.info("   ホスト: {}", host);
                    logger.info("   ポート: {}", port);
                    logger.info("   データベース: {}", database);
                    logger.info("   ユーザー名: {}", username != null ? username : "未設定");
                    
                } else if (databaseUrl.startsWith("jdbc:")) {
                    // 既にJDBC形式の場合はそのまま使用
                    System.setProperty("spring.datasource.url", databaseUrl);
                    converted = true;
                    logger.info("DATABASE_URLは既にJDBC形式です（静的初期化）");
                } else {
                    logger.warn("DATABASE_URLの形式が認識できません: {}", 
                        databaseUrl.length() > 50 ? databaseUrl.substring(0, 50) + "..." : databaseUrl);
                }
            } catch (URISyntaxException e) {
                logger.error("DATABASE_URLの解析に失敗しました: {}", e.getMessage());
            }
        } else {
            logger.info("DATABASE_URL環境変数が設定されていません（開発環境の可能性があります）");
        }
    }

    @PostConstruct
    public void convertDatabaseUrl() {
        // 静的初期化で既に変換されている場合は再変換しない
        if (converted) {
            return;
        }
        
        // 静的初期化が失敗した場合のフォールバック
        convertDatabaseUrlStatic();
    }
}
