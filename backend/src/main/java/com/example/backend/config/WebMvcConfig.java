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
 * CORS設定をWebMvcConfigurerで一元管理
 * Spring Boot公式推奨方式（CorsFilterとの併用は競合の原因となるため使用しない）
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {
    
    private static final Logger logger = LoggerFactory.getLogger(WebMvcConfig.class);
    
    // application.propertiesで定義されているcors.allowed-originsを読み取る
    // 環境変数CORS_ALLOWED_ORIGINSが設定されている場合はそれを使用
    // 設定されていない場合はapplication.propertiesのデフォルト値を使用
    @Value("${cors.allowed-origins}")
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

