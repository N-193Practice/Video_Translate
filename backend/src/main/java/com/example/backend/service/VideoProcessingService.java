package com.example.backend.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;

@Service
public class VideoProcessingService {
    
    private static final Logger logger = LoggerFactory.getLogger(VideoProcessingService.class);
    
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
    @Async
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
            GeminiService.TranscriptionResult transcription = geminiService.transcribe(audioPath, null);
            logger.info("=== GeminiService.transcribe() が正常に完了しました ===");
            String sourceText = transcription.getText();
            List<GeminiService.Segment> segments = transcription.getSegments();
            
            // ソース言語を検出（Geminiの結果から推測、またはデフォルトで"ja"）
            String sourceLang = detectSourceLanguage();
            updateProgress(videoId, 50, "文字起こし完了");
            
            logger.info("文字起こし完了: {} 文字, {} セグメント, 推定言語: {}", 
                sourceText.length(), segments.size(), sourceLang);
            
            // 3. 元の言語のSRTファイルを生成
            if (!targetLanguages.contains(sourceLang)) {
                Path originalSRT = subtitleService.generateOriginalSRT(videoId, segments, sourceLang);
                String originalSRTUrl = "http://localhost:8080/subtitles/" + videoId + "_" + sourceLang + ".vtt";
                videoStatusService.addSubtitle(videoId, sourceLang, originalSRTUrl, 
                    LANGUAGE_NAMES.getOrDefault(sourceLang, sourceLang));
                videoStatusService.setSubtitleFilePath(videoId, sourceLang, originalSRT.toString());
            }
            
            // 4. 各言語に翻訳してSRTファイルを生成 (50-90%)
            int totalLanguages = targetLanguages.size();
            int processedLanguages = 0;
            
            for (String targetLang : targetLanguages) {
                if (targetLang.equals(sourceLang)) {
                    // 元の言語の場合は翻訳不要
                    continue;
                }
                
                int progress = 50 + (int) (40.0 * processedLanguages / totalLanguages);
                updateProgress(videoId, progress, 
                    String.format("%sに翻訳中...", LANGUAGE_NAMES.getOrDefault(targetLang, targetLang)));
                
                // 翻訳してSRTファイルを生成
                logger.info("=== SubtitleService.generateSRT() を呼び出します: {} -> {} ===", sourceLang, targetLang);
                Path srtPath = subtitleService.generateSRT(videoId, segments, targetLang, sourceLang);
                logger.info("=== SubtitleService.generateSRT() が正常に完了しました ===");
                String srtUrl = "http://localhost:8080/subtitles/" + videoId + "_" + targetLang + ".vtt";
                
                // データベースに字幕情報を保存
                videoStatusService.addSubtitle(videoId, targetLang, srtUrl, 
                    LANGUAGE_NAMES.getOrDefault(targetLang, targetLang));
                videoStatusService.setSubtitleFilePath(videoId, targetLang, srtPath.toString());
                
                processedLanguages++;
                logger.info("翻訳完了: {} -> {}", sourceLang, targetLang);
            }
            
            // 5. 処理完了 (90-100%)
            updateProgress(videoId, 90, "処理完了中...");
            videoStatusService.setStatus(videoId, "completed", 100);
            
            logger.info("動画処理が完了しました: videoId={}", videoId);
            
        } catch (RuntimeException | java.io.IOException | InterruptedException e) {
            logger.error("動画処理エラー: videoId={}", videoId, e);
            
            // エラーメッセージを詳細に記録
            String errorMessage = e.getMessage();
            if (errorMessage != null && errorMessage.contains("レート制限")) {
                logger.warn("APIレート制限エラーが発生しました。ユーザーに待機を促してください。");
            }
            
            videoStatusService.setStatus(videoId, "error", 0);
            if (e instanceof InterruptedException) {
                Thread.currentThread().interrupt();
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
     * ソース言語を検出（簡易版：デフォルトで"ja"を返す）
     * 実際の実装では、Geminiの結果から言語を検出するか、ユーザー入力を受け取る
     * @return ソース言語コード
     */
    private String detectSourceLanguage() {
        // 将来的に実装予定: 実際の言語検出ロジック
        // 現在はデフォルトで日本語を返す
        return "ja";
    }
}

