package com.example.backend.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.Arrays;
import java.util.List;

/**
 * Web MVC設定
 * CORS設定をWebMvcConfigurerでも追加（CorsFilterと併用）
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {
    
    private static final Logger logger = LoggerFactory.getLogger(WebMvcConfig.class);
    
    // 開発環境のデフォルト値: http://localhost:3000
    // 本番環境では環境変数CORS_ALLOWED_ORIGINSが必須
    @Value("${cors.allowed-origins:http://localhost:3000}")
    private String allowedOrigins;
    
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        // 環境変数から許可オリジンを取得（カンマ区切り対応）
        List<String> origins = Arrays.stream(allowedOrigins.split(","))
            .map(String::trim)
            .filter(s -> !s.isEmpty())
            .toList();
        
        if (origins.isEmpty()) {
            logger.warn("⚠️ WebMvcConfig: CORS設定: 許可オリジンが設定されていません。環境変数CORS_ALLOWED_ORIGINSを設定してください。");
        } else {
            logger.info("✅ WebMvcConfig: CORS設定を追加 - 許可オリジン = {}", origins);
        }
        
        registry.addMapping("/**")
            .allowedOrigins(origins.toArray(new String[0]))
            .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH")
            .allowedHeaders("*")
            .exposedHeaders("Content-Disposition", "Content-Type", "Content-Length")
            .allowCredentials(true)
            .maxAge(3600);
    }
}

