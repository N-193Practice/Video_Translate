package com.example.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class TranslationService {
    
    private static final Logger logger = LoggerFactory.getLogger(TranslationService.class);
    
    @Value("${app.translation.provider:gemini}")
    private String provider;
    
    @Value("${app.translation.gemini.api-key:}")
    private String geminiApiKey;
    
    @Value("${app.translation.gemini.api-url:https://generativelanguage.googleapis.com/v1beta}")
    private String geminiApiUrl;
    
    @Value("${app.translation.gemini.model:gemini-2.0-flash}")
    private String geminiModel;
    
    private WebClient webClient;
    private final ObjectMapper objectMapper;
    
    // 言語コードのマッピング
    private static final Map<String, String> LANGUAGE_MAP = new HashMap<>();
    static {
        LANGUAGE_MAP.put("ja", "Japanese");
        LANGUAGE_MAP.put("en", "English");
        LANGUAGE_MAP.put("fr", "French");
        LANGUAGE_MAP.put("es", "Spanish");
        LANGUAGE_MAP.put("de", "German");
        LANGUAGE_MAP.put("zh", "Chinese");
        LANGUAGE_MAP.put("ko", "Korean");
    }
    
    public TranslationService() {
        this.objectMapper = new ObjectMapper();
    }
    
    @jakarta.annotation.PostConstruct
    public void initWebClient() {
        // Gemini API用のWebClientを初期化（baseUrlを設定）
        this.webClient = WebClient.builder()
            .baseUrl(geminiApiUrl)
            .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
            .build();
    }
    
    /**
     * テキストを指定された言語に翻訳
     * @param text 翻訳するテキスト
     * @param targetLang ターゲット言語コード（ja, en, fr など）
     * @param sourceLang ソース言語コード（nullの場合は自動検出）
     * @return 翻訳されたテキスト
     */
    public String translate(String text, String targetLang, String sourceLang) {
        if (text == null || text.trim().isEmpty()) {
            return text;
        }
        
        // Gemini APIのみを使用
        if (!"gemini".equalsIgnoreCase(provider)) {
            logger.warn("翻訳プロバイダー '{}' はサポートされていません。Gemini APIを使用します。", provider);
        }
        return translateWithGemini(text, targetLang, sourceLang);
    }
    
    /**
     * Gemini APIで翻訳
     */
    private String translateWithGemini(String text, String targetLang, String sourceLang) {
        if (geminiApiKey == null || geminiApiKey.isEmpty()) {
            throw new IllegalStateException("Gemini APIキーが設定されていません。.envファイルにGEMINI_API_KEYを設定してください。");
        }
        
        try {
            String targetLanguageName = LANGUAGE_MAP.getOrDefault(targetLang, targetLang);
            String sourceLanguageName = sourceLang != null ? LANGUAGE_MAP.getOrDefault(sourceLang, sourceLang) : null;
            
            String prompt = sourceLanguageName != null
                ? String.format("Translate the following text from %s to %s. Only return the translated text, no explanations:\n\n%s", 
                    sourceLanguageName, targetLanguageName, text)
                : String.format("Translate the following text to %s. Only return the translated text, no explanations:\n\n%s", 
                    targetLanguageName, text);
            
            Map<String, Object> requestBody = new HashMap<>();
            Map<String, Object> contents = new HashMap<>();
            List<Map<String, Object>> parts = new ArrayList<>();
            parts.add(Map.of("text", prompt));
            contents.put("parts", parts);
            requestBody.put("contents", List.of(contents));
            
            logger.info("=== Gemini翻訳API呼び出し開始 ===");
            logger.info("翻訳: {} -> {}", sourceLang != null ? sourceLang : "auto", targetLang);
            logger.info("元のテキスト長: {} 文字", text.length());
            logger.info("API URL: {}/models/{}:generateContent", geminiApiUrl, geminiModel);
            logger.info("モデル: {}", geminiModel);
            logger.info("APIキー長: {} 文字", geminiApiKey != null ? geminiApiKey.length() : 0);
            
            long startTime = System.currentTimeMillis();
            logger.info("Gemini翻訳APIにリクエスト送信中...");
            
            String responseJson = webClient.post()
                .uri(uriBuilder -> uriBuilder
                    .path("/models/{model}:generateContent")
                    .queryParam("key", geminiApiKey)
                    .build(geminiModel))
                .body(BodyInserters.fromValue(requestBody))
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofMinutes(2))
                .block();
            
            long elapsedTime = System.currentTimeMillis() - startTime;
            logger.info("Gemini翻訳API応答受信完了 (所要時間: {} ms)", elapsedTime);
            
            if (responseJson == null) {
                logger.error("❌ Gemini翻訳APIからの応答が空です");
                throw new RuntimeException("Gemini APIからの応答が空です");
            }
            
            logger.info("✅ Gemini翻訳API応答受信: {} 文字", responseJson.length());
            logger.debug("Gemini翻訳API応答内容: {}", responseJson);
            
            JsonNode rootNode = objectMapper.readTree(responseJson);
            String translatedText = "";
            
            // レスポンスからテキストを取得
            JsonNode candidates = rootNode.path("candidates");
            if (candidates.isArray() && candidates.size() > 0) {
                JsonNode content = candidates.get(0).path("content");
                JsonNode responseParts = content.path("parts");
                if (responseParts.isArray() && responseParts.size() > 0) {
                    translatedText = responseParts.get(0).path("text").asText().trim();
                }
            }
            
            if (translatedText.isEmpty()) {
                throw new RuntimeException("Gemini APIからの翻訳結果が空です");
            }
            
            logger.info("✅ 翻訳が完了しました: {} 文字 -> {} 文字", text.length(), translatedText.length());
            return translatedText;
            
        } catch (Exception e) {
            logger.error("Gemini翻訳エラー", e);
            throw new RuntimeException("翻訳処理中にエラーが発生しました: " + e.getMessage(), e);
        }
    }
}

