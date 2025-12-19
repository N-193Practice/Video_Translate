package com.example.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Google Cloud Speech-to-Text APIを使用した音声文字起こしサービス
 * Gemini APIの音声認識機能を使用
 */
@Service
public class GeminiService {
    
    private static final Logger logger = LoggerFactory.getLogger(GeminiService.class);
    
    @Value("${app.gemini.api-key:}")
    private String apiKey;
    
    @Value("${app.gemini.model:gemini-2.0-flash}")
    private String model;
    
    @Value("${app.gemini.api-url:https://generativelanguage.googleapis.com/v1beta}")
    private String apiUrl;
    
    private final WebClient webClient;
    private final ObjectMapper objectMapper;
    private final TokenEstimator tokenEstimator;
    private final MonthlyUsageService monthlyUsageService;
    
    public GeminiService(
            @Value("${app.gemini.api-url:https://generativelanguage.googleapis.com/v1beta}") String apiUrl,
            TokenEstimator tokenEstimator,
            MonthlyUsageService monthlyUsageService) {
        this.webClient = WebClient.builder()
            .baseUrl(apiUrl)
            .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
            .build();
        this.objectMapper = new ObjectMapper();
        this.tokenEstimator = tokenEstimator;
        this.monthlyUsageService = monthlyUsageService;
    }
    
    @jakarta.annotation.PostConstruct
    public void validateApiKey() {
        if (apiKey == null || apiKey.isEmpty()) {
            logger.warn("⚠️ Gemini APIキーが設定されていません。.envファイルにGEMINI_API_KEYを設定してください。");
        } else {
            logger.info("✅ Gemini APIキーが設定されています（長さ: {} 文字）", apiKey.length());
        }
    }
    
    /**
     * 音声ファイルを文字起こし（リトライ機能付き）
     * @param audioPath 音声ファイルのパス
     * @param language 音声の言語コード（ja, en, fr など）。nullの場合は自動検出
     * @return 文字起こし結果（テキストとタイムスタンプ付きセグメント）
     */
    public TranscriptionResult transcribe(Path audioPath, String language) {
        return transcribeWithRetry(audioPath, language, 5); // 最大5回リトライ
    }
    
    /**
     * テキストから言語を検出
     * @param text 検出対象のテキスト
     * @return 言語コード（ja, en, fr など）。検出に失敗した場合はnull
     */
    public String detectLanguage(String text) {
        if (text == null || text.trim().isEmpty()) {
            logger.warn("テキストが空のため、言語検出をスキップします");
            return null;
        }
        
        if (apiKey == null || apiKey.isEmpty()) {
            logger.warn("Gemini APIキーが設定されていないため、言語検出をスキップします");
            return null;
        }
        
        try {
            // テキストの最初の500文字を使用（長すぎる場合は切り詰め）
            String textToAnalyze = text.length() > 500 ? text.substring(0, 500) : text;
            
            // トークン数を推定して月次制限をチェック
            String prompt = "以下のテキストの言語を検出してください。言語コード（ISO 639-1形式、例: ja, en, fr, es, de, zh, ko）のみを返してください。説明は不要です。\n\n" + textToAnalyze;
            long estimatedTokens = tokenEstimator.estimateTokens(prompt);
            monthlyUsageService.checkAndConsume(estimatedTokens);
            
            Map<String, Object> requestBody = new HashMap<>();
            Map<String, Object> contents = new HashMap<>();
            List<Map<String, Object>> parts = new ArrayList<>();
            parts.add(Map.of("text", prompt));
            contents.put("parts", parts);
            requestBody.put("contents", List.of(contents));
            
            logger.info("言語検出API呼び出し開始: テキスト長={}", textToAnalyze.length());
            
            String responseJson = webClient.post()
                .uri(uriBuilder -> uriBuilder
                    .path("/models/{model}:generateContent")
                    .queryParam("key", apiKey)
                    .build(model))
                .body(BodyInserters.fromValue(requestBody))
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofSeconds(30))
                .block();
            
            if (responseJson == null) {
                logger.warn("言語検出APIからの応答が空です");
                return null;
            }
            
            JsonNode rootNode = objectMapper.readTree(responseJson);
            String detectedLang = null;
            
            // レスポンスからテキストを取得
            JsonNode candidates = rootNode.path("candidates");
            if (candidates.isArray() && candidates.size() > 0) {
                JsonNode content = candidates.get(0).path("content");
                JsonNode responseParts = content.path("parts");
                if (responseParts.isArray() && responseParts.size() > 0) {
                    String responseText = responseParts.get(0).path("text").asText().trim().toLowerCase();
                    // 言語コードを抽出（2文字のコードを探す）
                    java.util.regex.Pattern pattern = java.util.regex.Pattern.compile("\\b(ja|en|fr|es|de|zh|ko|it|pt|ru|ar|hi|nl|sv|da|no|fi|pl|tr|cs|hu|ro|bg|hr|sk|sl|et|lv|lt|mt|ga|cy)\\b");
                    java.util.regex.Matcher matcher = pattern.matcher(responseText);
                    if (matcher.find()) {
                        detectedLang = matcher.group(1);
                    }
                }
            }
            
            if (detectedLang != null) {
                logger.info("言語検出成功: {}", detectedLang);
            } else {
                logger.warn("言語検出に失敗しました。レスポンス: {}", responseJson);
            }
            
            return detectedLang;
            
        } catch (Exception e) {
            logger.error("言語検出エラー", e);
            return null;
        }
    }
    
    /**
     * 音声ファイルを文字起こし（リトライ機能付き）
     * @param audioPath 音声ファイルのパス
     * @param language 音声の言語コード
     * @param maxRetries 最大リトライ回数
     * @return 文字起こし結果
     */
    @SuppressWarnings("java:S2925") // リトライ機能の実装上、ループ内でのThread.sleepは必要
    private TranscriptionResult transcribeWithRetry(Path audioPath, String language, int maxRetries) {
        if (apiKey == null || apiKey.isEmpty()) {
            throw new IllegalStateException("Gemini APIキーが設定されていません。.envファイルにGEMINI_API_KEYを設定してください。");
        }
        
        int attempt = 0;
        Exception lastException = null;
        
        logger.info("=== transcribeWithRetry開始: 最大リトライ回数={} ===", maxRetries);
        
        while (attempt <= maxRetries) {
            try {
                logger.info("=== 試行 {} / {} ===", attempt + 1, maxRetries + 1);
                
                if (attempt > 0) {
                    // リトライ前の待機時間
                    int waitSeconds = 0;
                    
                    // 1. Retry-Afterヘッダーを確認
                    String retryAfter = lastException instanceof WebClientResponseException 
                        ? ((WebClientResponseException) lastException).getHeaders().getFirst("Retry-After")
                        : null;
                    
                    // 2. レスポンスボディからRetryInfoを読み取る
                    if (lastException instanceof WebClientResponseException) {
                        try {
                            String responseBody = ((WebClientResponseException) lastException).getResponseBodyAsString();
                            if (responseBody != null && responseBody.contains("retryDelay")) {
                                JsonNode errorNode = objectMapper.readTree(responseBody);
                                JsonNode error = errorNode.path("error");
                                JsonNode details = error.path("details");
                                if (details.isArray()) {
                                    for (JsonNode detail : details) {
                                        if ("type.googleapis.com/google.rpc.RetryInfo".equals(detail.path("@type").asText())) {
                                            String retryDelayStr = detail.path("retryDelay").asText();
                                            // "7s" のような形式を秒数に変換
                                            if (retryDelayStr.endsWith("s")) {
                                                try {
                                                    waitSeconds = (int) Math.ceil(Double.parseDouble(retryDelayStr.substring(0, retryDelayStr.length() - 1)));
                                                    logger.info("リトライ {} / {}: RetryInfoから{}秒待機します...", 
                                                        attempt, maxRetries, waitSeconds);
                                                    break;
                                                } catch (NumberFormatException ignored) {
                                                    // パースに失敗した場合は次の方法を試す
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } catch (Exception e) {
                            logger.debug("RetryInfoの読み取りに失敗: {}", e.getMessage());
                        }
                    }
                    
                    // 3. Retry-Afterヘッダーを確認（RetryInfoがない場合）
                    if (waitSeconds == 0 && retryAfter != null) {
                        try {
                            waitSeconds = Integer.parseInt(retryAfter);
                            logger.info("リトライ {} / {}: Retry-Afterヘッダーに従い{}秒待機します...", 
                                attempt, maxRetries, waitSeconds);
                        } catch (NumberFormatException ignored) {
                            // パースに失敗した場合は指数バックオフを使用
                        }
                    }
                    
                    // 4. どちらもない場合は指数バックオフを使用
                    if (waitSeconds == 0) {
                        waitSeconds = (int) Math.min(Math.pow(2, attempt - 1) * 60, 600);
                        logger.info("リトライ {} / {}: 指数バックオフで{}秒待機してから再試行します...", attempt, maxRetries, waitSeconds);
                    }
                    
                    try {
                        Thread.sleep(waitSeconds * 1000L);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw new RuntimeException("リトライ待機中に中断されました", ie);
                    }
                    logger.info("待機完了。再試行します...");
                }
                
                logger.info("=== performTranscription() を呼び出します ===");
                TranscriptionResult result = performTranscription(audioPath, language);
                logger.info("=== performTranscription() が正常に完了しました ===");
                return result;
                
            } catch (WebClientResponseException e) {
                lastException = e;
                int statusCode = e.getStatusCode().value();
                
                logger.error("❌ WebClientResponseException発生: HTTP {}, メッセージ: {}", 
                    statusCode, e.getMessage());
                logger.error("レスポンスボディ: {}", e.getResponseBodyAsString());
                
                switch (statusCode) {
                case 401 -> {
                    logger.error("❌ 401エラー: APIキーが無効です");
                    throw new IllegalStateException("""
                        Gemini APIキーが無効です。
                        以下の点を確認してください：
                        1. .envファイルにGEMINI_API_KEYが設定されているか
                        2. APIキーが正しい形式か
                        3. APIキーが有効期限内か
                        4. バックエンドを再起動して.envファイルを読み込んだか""", e);
                }
                case 429 -> {
                    // レスポンスボディを確認して、クォータ制限（無料枠上限）かレート制限かを判定
                    String responseBody = e.getResponseBodyAsString();
                    boolean isQuotaExceeded = false;
                    
                    if (responseBody != null) {
                        // クォータ制限のキーワードをチェック
                        String lowerBody = responseBody.toLowerCase();
                        if (lowerBody.contains("quota") || 
                            lowerBody.contains("resource exhausted") ||
                            lowerBody.contains("billing") ||
                            lowerBody.contains("free tier") ||
                            lowerBody.contains("無料枠")) {
                            isQuotaExceeded = true;
                            logger.error("❌ 429エラー: 無料枠上限に達しました（クォータ制限）");
                        }
                    }
                    
                    if (isQuotaExceeded) {
                        // 無料枠上限の場合は即座にエラーをスロー（リトライしない）
                        throw new RuntimeException("無料枠上限に達しました。しばらく待ってから再試行するか、有料プランへのアップグレードを検討してください。", e);
                    }
                    
                    // レート制限の場合はリトライを試みる
                    logger.warn("⚠️ 429エラー: レート制限に達しました。attempt={}, maxRetries={}", attempt, maxRetries);
                    if (attempt < maxRetries) {
                        String retryAfter = e.getHeaders().getFirst("Retry-After");
                        if (retryAfter != null) {
                            try {
                                int seconds = Integer.parseInt(retryAfter);
                                logger.warn("APIレート制限エラー。Retry-After: {}秒。リトライします...", seconds);
                            } catch (NumberFormatException ignored) {
                                logger.warn("APIレート制限エラー。リトライします...");
                            }
                        } else {
                            logger.warn("APIレート制限エラー。リトライします...");
                        }
                        attempt++;
                        logger.info("attemptを{}に増やしました。次のループに進みます...", attempt);
                        continue;
                    } else {
                        logger.error("❌ リトライ回数を超えました。エラーをスローします");
                        String retryAfter = e.getHeaders().getFirst("Retry-After");
                        String errorMessage = "APIレート制限に達しました。";
                        if (retryAfter != null) {
                            try {
                                int seconds = Integer.parseInt(retryAfter);
                                int minutes = seconds / 60;
                                if (minutes > 0) {
                                    errorMessage += String.format(" 約%d分後に再試行してください。", minutes);
                                } else {
                                    errorMessage += String.format(" 約%d秒後に再試行してください。", seconds);
                                }
                            } catch (NumberFormatException ignored) {
                                errorMessage += " しばらく待ってから再試行してください。";
                            }
                        } else {
                            errorMessage += " しばらく待ってから再試行してください。";
                        }
                        throw new RuntimeException(errorMessage, e);
                    }
                }
                default -> {
                    logger.error("❌ その他のHTTPエラー: {}", statusCode);
                    throw new RuntimeException(
                        "Gemini API呼び出しエラー: HTTP " + e.getStatusCode() + " - " + e.getMessage(), e);
                }
                }
            } catch (Exception e) {
                logger.error("❌ その他の例外発生: {}", e.getClass().getSimpleName(), e);
                throw new RuntimeException("文字起こし処理中にエラーが発生しました: " + e.getMessage(), e);
            }
        }
        
        logger.error("❌ 予期しないエラー: ループを抜けました");
        throw new RuntimeException("文字起こし処理が失敗しました", lastException);
    }
    
    /**
     * 実際の文字起こしAPI呼び出しを実行
     * Gemini APIのマルチモーダル機能を使用して音声を文字起こし
     */
    private TranscriptionResult performTranscription(Path audioPath, String language) {
        try {
            logger.info("=== Gemini API呼び出し開始 ===");
            logger.info("音声ファイル: {}", audioPath);
            logger.info("言語指定: {}", language != null ? language : "自動検出");
            logger.info("モデル: {}", model);
            logger.info("API URL: {}/models/{}:generateContent", apiUrl, model);
            logger.info("APIキー長: {} 文字", apiKey != null ? apiKey.length() : 0);
            
            Resource audioResource = new FileSystemResource(audioPath);
            if (!audioResource.exists()) {
                throw new RuntimeException("音声ファイルが存在しません: " + audioPath);
            }
            long fileSize = audioResource.contentLength();
            logger.info("音声ファイルサイズ: {} bytes ({} MB)", fileSize, fileSize / (1024 * 1024));
            
            // トークン数を推定して月次制限をチェック（API呼び出し前にチェック）
            long estimatedTokens = tokenEstimator.estimateTokensForAudio(fileSize);
            logger.info("推定トークン数: {} tokens", estimatedTokens);
            monthlyUsageService.checkAndConsume(estimatedTokens);
            
            // 音声ファイルをBase64エンコード（メモリ効率を考慮）
            // 注意: Base64エンコードが必要なため、完全なストリーミングは難しい
            // ただし、try-with-resourcesでInputStreamを確実にクローズしてメモリを解放
            byte[] audioBytes;
            try (java.io.InputStream inputStream = audioResource.getInputStream()) {
                audioBytes = inputStream.readAllBytes();
            }
            // Base64エンコード（メモリ使用量は約1.33倍になる）
            String audioBase64 = Base64.getEncoder().encodeToString(audioBytes);
            // 元のバイト配列への参照を解放（GCが早く回収できるように）
            audioBytes = null;
            
            // リクエストボディを構築（Gemini 2.0 Flash形式）
            // 注意: inlineDataはキャメルケース、mimeTypeもキャメルケース
            Map<String, Object> requestBody = new HashMap<>();
            List<Map<String, Object>> parts = new ArrayList<>();
            
            // 音声データを含むパート（inlineDataをキャメルケースで指定）
            Map<String, Object> inlineData = new HashMap<>();
            inlineData.put("mimeType", "audio/mp3"); // MP3形式
            inlineData.put("data", audioBase64);
            
            Map<String, Object> audioPart = new HashMap<>();
            audioPart.put("inlineData", inlineData);
            parts.add(audioPart);
            
            // プロンプトパート（文字起こしの指示）
            String prompt = "音声を全文文字起こししてください。改行を入れて自然な段落にしてください。";
            if (language != null && !language.isEmpty()) {
                prompt += "言語は " + language + " です。";
            }
            parts.add(Map.of("text", prompt));
            
            Map<String, Object> contents = new HashMap<>();
            contents.put("parts", parts);
            requestBody.put("contents", List.of(contents));
            
            logger.info("Gemini APIにリクエスト送信中...");
            long startTime = System.currentTimeMillis();
            
            // APIを呼び出し（Gemini 2.0 Flash用）
            String responseJson = webClient.post()
                .uri(uriBuilder -> uriBuilder
                    .path("/models/{model}:generateContent")
                    .queryParam("key", apiKey)
                    .build(model))
                .body(BodyInserters.fromValue(requestBody))
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofMinutes(10))
                .block();
            
            long elapsedTime = System.currentTimeMillis() - startTime;
            logger.info("Gemini API応答受信完了 (所要時間: {} ms)", elapsedTime);
            
            if (responseJson == null) {
                logger.error("❌ Gemini APIからの応答が空です");
                throw new RuntimeException("Gemini APIからの応答が空です");
            }
            
            logger.info("✅ Gemini API応答受信: {} 文字", responseJson.length());
            logger.debug("Gemini API応答内容: {}", responseJson);
            
            // JSONをパース
            JsonNode rootNode = objectMapper.readTree(responseJson);
            
            TranscriptionResult result = new TranscriptionResult();
            
            // レスポンスからテキストを取得
            JsonNode candidates = rootNode.path("candidates");
            if (candidates.isArray() && candidates.size() > 0) {
                JsonNode content = candidates.get(0).path("content");
                JsonNode responseParts = content.path("parts");
                if (responseParts.isArray() && responseParts.size() > 0) {
                    String text = responseParts.get(0).path("text").asText();
                    result.setText(text);
                }
            }
            
            // セグメント（タイムスタンプ付き）を生成
            // 注: Gemini APIは直接タイムスタンプを返さないため、簡易的にセグメントを生成
            List<Segment> segments = generateSegmentsFromText(result.getText());
            result.setSegments(segments);
            
            logger.info("✅ 文字起こしが完了しました。テキスト長: {} 文字, セグメント数: {}", 
                result.getText().length(), result.getSegments().size());
            
            return result;
            
        } catch (WebClientResponseException e) {
            logger.error("❌ WebClientResponseException: HTTP {}, レスポンス: {}", 
                e.getStatusCode(), e.getResponseBodyAsString());
            throw e;
        } catch (RuntimeException e) {
            logger.error("❌ RuntimeException: {}", e.getMessage(), e);
            throw e;
        } catch (Exception e) {
            logger.error("❌ 文字起こしエラー: {}", audioPath, e);
            throw new RuntimeException("文字起こし処理中にエラーが発生しました: " + e.getMessage(), e);
        }
    }
    
    /**
     * テキストからセグメントを生成（簡易版）
     * 実際の実装では、より高度なセグメンテーションが必要
     */
    private List<Segment> generateSegmentsFromText(String text) {
        List<Segment> segments = new ArrayList<>();
        if (text == null || text.isEmpty()) {
            return segments;
        }
        
        // 文単位で分割（簡易版）
        String[] sentences = text.split("[。！？\\.\\!\\?]");
        double currentTime = 0.0;
        double segmentDuration = 3.0; // 各セグメントを3秒と仮定
        
        for (int i = 0; i < sentences.length; i++) {
            String sentence = sentences[i].trim();
            if (sentence.isEmpty()) {
                continue;
            }
            
            Segment segment = new Segment();
            segment.setId(i);
            segment.setStart(currentTime);
            segment.setEnd(currentTime + segmentDuration);
            segment.setText(sentence);
            segments.add(segment);
            
            currentTime += segmentDuration;
        }
        
        return segments;
    }
    
    /**
     * 文字起こし結果
     */
    public static class TranscriptionResult {
        private String text;
        private List<Segment> segments = new ArrayList<>();
        
        public String getText() {
            return text;
        }
        
        public void setText(String text) {
            this.text = text;
        }
        
        public List<Segment> getSegments() {
            return segments;
        }
        
        public void setSegments(List<Segment> segments) {
            this.segments = segments;
        }
    }
    
    /**
     * セグメント（タイムスタンプ付きテキスト）
     */
    public static class Segment {
        private int id;
        private double start; // 開始時間（秒）
        private double end;   // 終了時間（秒）
        private String text;
        
        public int getId() {
            return id;
        }
        
        public void setId(int id) {
            this.id = id;
        }
        
        public double getStart() {
            return start;
        }
        
        public void setStart(double start) {
            this.start = start;
        }
        
        public double getEnd() {
            return end;
        }
        
        public void setEnd(double end) {
            this.end = end;
        }
        
        public String getText() {
            return text;
        }
        
        public void setText(String text) {
            this.text = text;
        }
    }
}

