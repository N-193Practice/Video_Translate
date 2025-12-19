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
    private final TokenEstimator tokenEstimator;
    private final MonthlyUsageService monthlyUsageService;
    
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
    
    public TranslationService(
            TokenEstimator tokenEstimator,
            MonthlyUsageService monthlyUsageService) {
        this.objectMapper = new ObjectMapper();
        this.tokenEstimator = tokenEstimator;
        this.monthlyUsageService = monthlyUsageService;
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
     * 複数のテキストをまとめて翻訳（バッチ翻訳）
     * レート制限を回避するため、複数のセグメントを1リクエストで翻訳します
     * @param texts 翻訳するテキストのリスト
     * @param targetLang ターゲット言語コード（ja, en, fr など）
     * @param sourceLang ソース言語コード（nullの場合は自動検出）
     * @return 翻訳されたテキストのリスト（入力順序と同じ）
     */
    public List<String> translateBatch(List<String> texts, String targetLang, String sourceLang) {
        if (texts == null || texts.isEmpty()) {
            return texts;
        }
        
        // 空のテキストのみの場合はそのまま返す
        if (texts.stream().allMatch(text -> text == null || text.trim().isEmpty())) {
            return texts;
        }
        
        // Gemini APIのみを使用
        if (!"gemini".equalsIgnoreCase(provider)) {
            logger.warn("翻訳プロバイダー '{}' はサポートされていません。Gemini APIを使用します。", provider);
        }
        
        logger.info("バッチ翻訳を開始: {} セグメント, {} -> {}", 
            texts.size(), sourceLang != null ? sourceLang : "auto", targetLang);
        
        return translateBatchWithGemini(texts, targetLang, sourceLang);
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
            
            // トークン数を推定して月次制限をチェック（API呼び出し前にチェック）
            long estimatedTokens = tokenEstimator.estimateTokens(prompt);
            logger.info("推定トークン数: {} tokens", estimatedTokens);
            monthlyUsageService.checkAndConsume(estimatedTokens);
            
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
    
    /**
     * Gemini APIでバッチ翻訳
     * 複数のセグメントを1リクエストで翻訳し、結果を分割して返す
     */
    private List<String> translateBatchWithGemini(List<String> texts, String targetLang, String sourceLang) {
        if (geminiApiKey == null || geminiApiKey.isEmpty()) {
            throw new IllegalStateException("Gemini APIキーが設定されていません。.envファイルにGEMINI_API_KEYを設定してください。");
        }
        
        try {
            String targetLanguageName = LANGUAGE_MAP.getOrDefault(targetLang, targetLang);
            String sourceLanguageName = sourceLang != null ? LANGUAGE_MAP.getOrDefault(sourceLang, sourceLang) : null;
            
            // 各セグメントに番号を付けて結合
            // 形式: [1] テキスト1\n[2] テキスト2\n...
            StringBuilder batchText = new StringBuilder();
            for (int i = 0; i < texts.size(); i++) {
                String text = texts.get(i);
                if (text != null && !text.trim().isEmpty()) {
                    batchText.append("[").append(i + 1).append("] ").append(text.trim());
                    if (i < texts.size() - 1) {
                        batchText.append("\n\n");
                    }
                }
            }
            
            String prompt = sourceLanguageName != null
                ? String.format("Translate the following numbered segments from %s to %s. " +
                    "Keep the same numbering format [1], [2], etc. and translate each segment. " +
                    "Only return the translated segments with their numbers, no explanations:\n\n%s", 
                    sourceLanguageName, targetLanguageName, batchText.toString())
                : String.format("Translate the following numbered segments to %s. " +
                    "Keep the same numbering format [1], [2], etc. and translate each segment. " +
                    "Only return the translated segments with their numbers, no explanations:\n\n%s", 
                    targetLanguageName, batchText.toString());
            
            // トークン数を推定して月次制限をチェック（API呼び出し前にチェック）
            long estimatedTokens = tokenEstimator.estimateTokensForBatch(texts);
            logger.info("推定トークン数: {} tokens (バッチ翻訳)", estimatedTokens);
            monthlyUsageService.checkAndConsume(estimatedTokens);
            
            Map<String, Object> requestBody = new HashMap<>();
            Map<String, Object> contents = new HashMap<>();
            List<Map<String, Object>> parts = new ArrayList<>();
            parts.add(Map.of("text", prompt));
            contents.put("parts", parts);
            requestBody.put("contents", List.of(contents));
            
            logger.info("=== Geminiバッチ翻訳API呼び出し開始 ===");
            logger.info("翻訳: {} -> {} ({} セグメント)", sourceLang != null ? sourceLang : "auto", targetLang, texts.size());
            logger.info("合計テキスト長: {} 文字", batchText.length());
            logger.info("API URL: {}/models/{}:generateContent", geminiApiUrl, geminiModel);
            logger.info("モデル: {}", geminiModel);
            
            long startTime = System.currentTimeMillis();
            logger.info("Geminiバッチ翻訳APIにリクエスト送信中...");
            
            String responseJson = webClient.post()
                .uri(uriBuilder -> uriBuilder
                    .path("/models/{model}:generateContent")
                    .queryParam("key", geminiApiKey)
                    .build(geminiModel))
                .body(BodyInserters.fromValue(requestBody))
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofMinutes(5)) // バッチ翻訳は時間がかかる可能性があるため5分に設定
                .block();
            
            long elapsedTime = System.currentTimeMillis() - startTime;
            logger.info("Geminiバッチ翻訳API応答受信完了 (所要時間: {} ms)", elapsedTime);
            
            if (responseJson == null) {
                logger.error("❌ Geminiバッチ翻訳APIからの応答が空です");
                throw new RuntimeException("Gemini APIからの応答が空です");
            }
            
            logger.info("✅ Geminiバッチ翻訳API応答受信: {} 文字", responseJson.length());
            logger.debug("Geminiバッチ翻訳API応答内容: {}", responseJson);
            
            JsonNode rootNode = objectMapper.readTree(responseJson);
            String translatedBatchText = "";
            
            // レスポンスからテキストを取得
            JsonNode candidates = rootNode.path("candidates");
            if (candidates.isArray() && candidates.size() > 0) {
                JsonNode content = candidates.get(0).path("content");
                JsonNode responseParts = content.path("parts");
                if (responseParts.isArray() && responseParts.size() > 0) {
                    translatedBatchText = responseParts.get(0).path("text").asText().trim();
                }
            }
            
            if (translatedBatchText.isEmpty()) {
                throw new RuntimeException("Gemini APIからの翻訳結果が空です");
            }
            
            // 翻訳結果をパースして各セグメントに分割
            List<String> translatedTexts = parseBatchTranslationResult(translatedBatchText, texts.size());
            
            logger.info("✅ バッチ翻訳が完了しました: {} セグメント", translatedTexts.size());
            return translatedTexts;
            
        } catch (Exception e) {
            logger.error("Geminiバッチ翻訳エラー", e);
            throw new RuntimeException("バッチ翻訳処理中にエラーが発生しました: " + e.getMessage(), e);
        }
    }
    
    /**
     * バッチ翻訳の結果をパースして各セグメントに分割
     * 形式: [1] 翻訳テキスト1\n[2] 翻訳テキスト2\n...
     */
    private List<String> parseBatchTranslationResult(String translatedBatchText, int expectedCount) {
        List<String> results = new ArrayList<>();
        
        // 番号付きセグメントを正規表現で抽出
        // パターン: [数字] テキスト（次の[数字]または終端まで）
        java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("\\[(\\d+)\\](.*?)(?=\\[\\d+\\]|$)", 
            java.util.regex.Pattern.DOTALL);
        java.util.regex.Matcher matcher = pattern.matcher(translatedBatchText);
        
        Map<Integer, String> translatedMap = new HashMap<>();
        while (matcher.find()) {
            int segmentNumber = Integer.parseInt(matcher.group(1));
            String translatedText = matcher.group(2).trim();
            translatedMap.put(segmentNumber, translatedText);
        }
        
        // 順番に結果を構築（見つからない場合は元のテキストまたは空文字列）
        for (int i = 1; i <= expectedCount; i++) {
            String translated = translatedMap.getOrDefault(i, "");
            results.add(translated);
        }
        
        // パースに失敗した場合、改行で分割して順番に割り当て（フォールバック）
        if (translatedMap.isEmpty() || results.stream().allMatch(String::isEmpty)) {
            logger.warn("番号付きパースに失敗。改行で分割してフォールバック処理を実行します。");
            String[] lines = translatedBatchText.split("\n\n|\n");
            results.clear();
            for (int i = 0; i < expectedCount; i++) {
                if (i < lines.length) {
                    // 行頭の番号や記号を除去
                    String line = lines[i].trim();
                    line = line.replaceFirst("^\\[\\d+\\]\\s*", ""); // [1] などの番号を除去
                    line = line.replaceFirst("^\\d+\\.\\s*", ""); // 1. などの番号を除去
                    results.add(line);
                } else {
                    results.add("");
                }
            }
        }
        
        logger.info("バッチ翻訳結果をパース: 期待数={}, 実際の数={}", expectedCount, results.size());
        return results;
    }
}

