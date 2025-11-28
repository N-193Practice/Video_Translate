package com.example.backend.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

import java.util.Arrays;
import java.util.List;

@Configuration
public class CorsConfig {
    
    private static final Logger logger = LoggerFactory.getLogger(CorsConfig.class);

    // 開発環境のデフォルト値: http://localhost:3000
    // 本番環境では環境変数CORS_ALLOWED_ORIGINSが必須
    @Value("${cors.allowed-origins:http://localhost:3000}")
    private String allowedOrigins;

    @Bean
    public CorsFilter corsFilter() {
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        CorsConfiguration config = new CorsConfiguration();
        
        // 環境変数から許可オリジンを取得（カンマ区切り対応）
        // 空白をトリムして空文字列を除外
        List<String> origins = Arrays.stream(allowedOrigins.split(","))
            .map(String::trim)
            .filter(s -> !s.isEmpty())
            .toList();
        
        if (origins.isEmpty()) {
            logger.warn("⚠️ CORS設定: 許可オリジンが設定されていません。環境変数CORS_ALLOWED_ORIGINSを設定してください。");
        } else {
            logger.info("✅ CORS設定: 許可オリジン = {}", origins);
        }
        config.setAllowedOrigins(origins);
        
        config.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));
        config.setAllowedHeaders(Arrays.asList("*"));
        // ダウンロード時に必要なヘッダーを明示的に公開
        config.setExposedHeaders(Arrays.asList(
            "Content-Disposition",
            "Content-Type",
            "Content-Length"
        ));
        config.setAllowCredentials(true);
        config.setMaxAge(3600L);
        
        // すべてのパスにCORS設定を適用
        source.registerCorsConfiguration("/**", config);
        return new CorsFilter(source);
    }
}

