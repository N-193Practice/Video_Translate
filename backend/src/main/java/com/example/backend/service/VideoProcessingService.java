package com.example.backend.service;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VideoProcessingService {
    
    private static final Logger logger = LoggerFactory.getLogger(VideoProcessingService.class);
    
    @Value("${app.base-url:http://localhost:8080}")
    private String baseUrl;
    
    @Autowired
    private AudioExtractionService audioExtractionService;
    
    @Autowired
    private GeminiService geminiService;
    
    @Autowired
    private SubtitleService subtitleService;
    
    @Autowired
    private VideoStatusService videoStatusService;
    
    // 言語名のマッピング
    private static final Map<String, String> LANGUAGE_NAMES = Map.of(
        "ja", "日本語",
        "en", "英語",
        "fr", "フランス語",
        "es", "スペイン語",
        "de", "ドイツ語",
        "zh", "中国語",
        "ko", "韓国語"
    );
    
    /**
     * 動画処理を非同期で実行
     * @param videoId 動画ID
     * @param videoPath 動画ファイルのパス
     * @param targetLanguages 翻訳対象の言語コードリスト
     */
    @Async("taskExecutor")
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void processVideo(String videoId, Path videoPath, List<String> targetLanguages) {
        try {
            logger.info("動画処理を開始: videoId={}, languages={}", videoId, targetLanguages);
            
            // 1. 音声抽出 (0-20%)
            updateProgress(videoId, 0, "音声抽出中...");
            Path audioPath = audioExtractionService.extractAudio(videoPath, videoId);
            updateProgress(videoId, 20, "音声抽出完了");
            
            // 2. 文字起こし (20-50%)
            updateProgress(videoId, 20, "文字起こし中...");
            logger.info("=== GeminiService.transcribe() を呼び出します ===");
            GeminiService.TranscriptionResult transcription;
            try {
                transcription = geminiService.transcribe(audioPath, null);
                logger.info("=== GeminiService.transcribe() が正常に完了しました ===");
            } catch (org.springframework.web.server.ResponseStatusException e) {
                // 月次制限エラーを検出
                if (e.getStatusCode().value() == 503) {
                    logger.error("Gemini API月次制限エラー: videoId={}", videoId, e);
                    videoStatusService.setStatus(videoId, "error", 0, 
                        e.getReason() != null ? e.getReason() : "今月のGemini利用上限（500円相当）に達しました。来月までお待ちいただくか、有料プランへのアップグレードを検討してください。");
                    return; // 即座に処理を終了
                }
                // その他のResponseStatusExceptionは再スロー
                throw e;
            } catch (RuntimeException e) {
                // Gemini APIのエラーを検出
                String errorMessage = e.getMessage();
                if (errorMessage != null && (errorMessage.contains("レート制限") || 
                    errorMessage.contains("429") || 
                    errorMessage.contains("quota") ||
                    errorMessage.contains("無料") ||
                    errorMessage.contains("上限"))) {
                    logger.error("Gemini API無料枠上限エラー: videoId={}", videoId, e);
                    videoStatusService.setStatus(videoId, "error", 0, "無料枠上限に達しました。しばらく待ってから再試行するか、有料プランへのアップグレードを検討してください。");
                    return; // 即座に処理を終了
                }
                // その他のエラーは再スロー
                throw e;
            }
            String sourceText = transcription.getText();
            List<GeminiService.Segment> segments = transcription.getSegments();
            
            // ソース言語を検出（文字起こしテキストから推測）
            String sourceLang = detectSourceLanguage(sourceText, segments);
            updateProgress(videoId, 50, "文字起こし完了");
            
            logger.info("文字起こし完了: {} 文字, {} セグメント, 推定言語: {}", 
                sourceText.length(), segments.size(), sourceLang);
            
            // 3. 各言語について字幕ファイルを生成 (50-90%)
            // 選択されたすべての言語について字幕を生成する
            // ソース言語が選択言語に含まれている場合でも、元のテキストで字幕を生成する
            int totalLanguages = targetLanguages.size();
            int processedLanguages = 0;
            
            for (String targetLang : targetLanguages) {
                int progress = 50 + (int) (40.0 * processedLanguages / totalLanguages);
                
                if (targetLang.equals(sourceLang)) {
                    // ソース言語と同じ場合は翻訳不要（元のテキストで字幕を生成）
                    updateProgress(videoId, progress, 
                        String.format("%sの字幕を生成中...", LANGUAGE_NAMES.getOrDefault(targetLang, targetLang)));
                    
                    logger.info("=== SubtitleService.generateOriginalSRT() を呼び出します: {} ===", targetLang);
                    Path originalSRT = subtitleService.generateOriginalSRT(videoId, segments, targetLang);
                    logger.info("=== SubtitleService.generateOriginalSRT() が正常に完了しました ===");
                    String originalSRTUrl = baseUrl + "/subtitles/" + videoId + "_" + targetLang + ".vtt";
                    
                    // データベースに字幕情報を保存
                    videoStatusService.addSubtitle(videoId, targetLang, originalSRTUrl, 
                        LANGUAGE_NAMES.getOrDefault(targetLang, targetLang));
                    videoStatusService.setSubtitleFilePath(videoId, targetLang, originalSRT.toString());
                    
                    logger.info("元の言語の字幕を生成しました: {}", targetLang);
                } else {
                    // ソース言語と異なる場合は翻訳して字幕を生成
                    updateProgress(videoId, progress, 
                        String.format("%sに翻訳中...", LANGUAGE_NAMES.getOrDefault(targetLang, targetLang)));
                    
                    try {
                        // 翻訳してSRTファイルを生成
                        logger.info("=== SubtitleService.generateSRT() を呼び出します: {} -> {} ===", sourceLang, targetLang);
                        Path srtPath = subtitleService.generateSRT(videoId, segments, targetLang, sourceLang);
                        logger.info("=== SubtitleService.generateSRT() が正常に完了しました ===");
                        String srtUrl = baseUrl + "/subtitles/" + videoId + "_" + targetLang + ".vtt";
                        
                        // データベースに字幕情報を保存
                        videoStatusService.addSubtitle(videoId, targetLang, srtUrl, 
                            LANGUAGE_NAMES.getOrDefault(targetLang, targetLang));
                        videoStatusService.setSubtitleFilePath(videoId, targetLang, srtPath.toString());
                        
                        logger.info("翻訳完了: {} -> {}", sourceLang, targetLang);
                    } catch (org.springframework.web.server.ResponseStatusException e) {
                        // 月次制限エラーを検出
                        if (e.getStatusCode().value() == 503) {
                            logger.error("Gemini API月次制限エラー（翻訳中）: videoId={}, lang={}", videoId, targetLang, e);
                            videoStatusService.setStatus(videoId, "error", 0, 
                                e.getReason() != null ? e.getReason() : "今月のGemini利用上限（500円相当）に達しました。来月までお待ちいただくか、有料プランへのアップグレードを検討してください。");
                            return; // 即座に処理を終了
                        }
                        // その他のResponseStatusExceptionは再スロー
                        throw e;
                    } catch (RuntimeException e) {
                        // その他のエラーをチェック
                        String errorMessage = e.getMessage();
                        if (errorMessage != null && (errorMessage.contains("上限") || 
                            errorMessage.contains("quota") ||
                            errorMessage.contains("制限"))) {
                            logger.error("Gemini API制限エラー（翻訳中）: videoId={}, lang={}", videoId, targetLang, e);
                            videoStatusService.setStatus(videoId, "error", 0, 
                                "Gemini APIの利用制限に達しました。しばらく待ってから再試行してください。");
                            return; // 即座に処理を終了
                        }
                        // その他のエラーは再スロー
                        throw e;
                    }
                }
                
                processedLanguages++;
            }
            
            // 5. 処理完了 (90-100%)
            updateProgress(videoId, 90, "処理完了中...");
            
            // 6. 一時ファイル（音声ファイル）を削除してメモリを節約
            try {
                Path audioFilePath = audioExtractionService.getAudioPath(videoId);
                if (java.nio.file.Files.exists(audioFilePath)) {
                    java.nio.file.Files.delete(audioFilePath);
                    logger.info("一時音声ファイルを削除しました: {}", audioFilePath);
                }
            } catch (Exception e) {
                logger.warn("一時音声ファイルの削除に失敗しました（無視）: {}", e.getMessage());
            }
            
            videoStatusService.setStatus(videoId, "completed", 100);
            
            logger.info("動画処理が完了しました: videoId={}", videoId);
            
        } catch (org.springframework.transaction.TransactionException e) {
            logger.error("トランザクションエラー: videoId={}", videoId, e);
            try {
                videoStatusService.setStatus(videoId, "error", 0, "データベース処理中にエラーが発生しました。");
            } catch (Exception ex) {
                logger.error("エラーステータス更新に失敗: videoId={}", videoId, ex);
            }
        } catch (org.springframework.dao.DataAccessException e) {
            logger.error("データベースアクセスエラー: videoId={}", videoId, e);
            try {
                videoStatusService.setStatus(videoId, "error", 0, "データベース接続エラーが発生しました。");
            } catch (Exception ex) {
                logger.error("エラーステータス更新に失敗: videoId={}", videoId, ex);
            }
        } catch (RuntimeException e) {
            logger.error("動画処理エラー: videoId={}", videoId, e);
            
            // エラーメッセージを詳細に記録
            String errorMessage = e.getMessage();
            String userMessage = "動画処理中にエラーが発生しました。";
            
            if (errorMessage != null) {
                if (errorMessage.contains("レート制限") || errorMessage.contains("429") || 
                    errorMessage.contains("quota") || errorMessage.contains("無料")) {
                    userMessage = "無料枠上限に達しました。しばらく待ってから再試行するか、有料プランへのアップグレードを検討してください。";
                    logger.warn("API無料枠上限エラーが発生しました。");
                } else if (errorMessage.contains("APIキー")) {
                    userMessage = "APIキーの設定に問題があります。管理者にお問い合わせください。";
                }
            }
            
            try {
                videoStatusService.setStatus(videoId, "error", 0, userMessage);
            } catch (Exception ex) {
                logger.error("エラーステータス更新に失敗: videoId={}", videoId, ex);
            }
        } catch (java.io.IOException | InterruptedException e) {
            logger.error("動画処理エラー: videoId={}", videoId, e);
            try {
                videoStatusService.setStatus(videoId, "error", 0, "動画処理中にエラーが発生しました: " + e.getMessage());
            } catch (Exception ex) {
                logger.error("エラーステータス更新に失敗: videoId={}", videoId, ex);
            }
            
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
            }
        } catch (Exception e) {
            logger.error("予期しないエラー: videoId={}", videoId, e);
            try {
                videoStatusService.setStatus(videoId, "error", 0, "予期しないエラーが発生しました: " + e.getMessage());
            } catch (Exception ex) {
                logger.error("エラーステータス更新に失敗: videoId={}", videoId, ex);
            }
        }
    }
    
    /**
     * 進捗状況を更新
     */
    private void updateProgress(String videoId, int progress, String message) {
        videoStatusService.setStatus(videoId, "processing", progress);
        logger.info("進捗更新: videoId={}, progress={}%, message={}", videoId, progress, message);
    }
    
    /**
     * ソース言語を検出
     * 文字起こしテキストから言語を推測する
     * @param text 文字起こしテキスト
     * @param segments セグメント（将来的に使用する可能性があるため保持）
     * @return ソース言語コード
     */
    @SuppressWarnings("java:S1172") // 将来的に使用する可能性があるため
    private String detectSourceLanguage(String text, List<GeminiService.Segment> segments) {
        if (text == null || text.trim().isEmpty()) {
            logger.warn("文字起こしテキストが空のため、デフォルトで日本語を返します");
            return "ja";
        }
        
        // Gemini APIに言語検出を依頼
        try {
            String detectedLang = geminiService.detectLanguage(text);
            if (detectedLang != null && !detectedLang.isEmpty()) {
                logger.info("言語検出結果: {}", detectedLang);
                return detectedLang;
            }
        } catch (Exception e) {
            logger.warn("言語検出に失敗しました: {}. デフォルトで日本語を返します", e.getMessage());
        }
        
        // フォールバック: デフォルトで日本語を返す
        logger.warn("言語検出が失敗したため、デフォルトで日本語を返します");
        return "ja";
    }
}

