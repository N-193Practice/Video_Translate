package com.example.backend.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

@Service
public class SubtitleService {
    
    private static final Logger logger = LoggerFactory.getLogger(SubtitleService.class);
    
    @Autowired
    private TranslationService translationService;
    
    @Value("${app.video.subtitle-dir:uploads/subtitles}")
    private String subtitleDir;
    
    /**
     * SRT字幕ファイルを生成
     * @param videoId 動画ID
     * @param segments 文字起こしセグメント（元の言語）
     * @param targetLang ターゲット言語コード
     * @param sourceLang ソース言語コード（翻訳元）
     * @return 生成されたSRTファイルのパス
     */
    public Path generateSRT(String videoId, List<GeminiService.Segment> segments, 
                           String targetLang, String sourceLang) throws IOException {
        
        // 字幕ディレクトリを作成
        Path subtitlePath = Paths.get(subtitleDir);
        if (!Files.exists(subtitlePath)) {
            Files.createDirectories(subtitlePath);
        }
        
        // SRTファイルのパス
        Path srtFilePath = subtitlePath.resolve(videoId + "_" + targetLang + ".srt");
        
        logger.info("SRTファイルを生成中: {} ({} -> {})", srtFilePath, sourceLang, targetLang);
        
        // バッチ翻訳: すべてのセグメントテキストをまとめて翻訳
        logger.info("セグメント数: {}, バッチ翻訳を実行中...", segments.size());
        List<String> segmentTexts = segments.stream()
            .map(GeminiService.Segment::getText)
            .toList();
        
        List<String> translatedTexts = translationService.translateBatch(segmentTexts, targetLang, sourceLang);
        logger.info("バッチ翻訳完了: {} セグメント", translatedTexts.size());
        
        // 翻訳結果を使ってSRTファイルを生成
        StringBuilder srtContent = new StringBuilder();
        int subtitleIndex = 1;
        
        for (int i = 0; i < segments.size(); i++) {
            GeminiService.Segment segment = segments.get(i);
            String translatedText = i < translatedTexts.size() ? translatedTexts.get(i) : segment.getText();
            
            // タイムスタンプをSRT形式に変換
            String startTime = formatSRTTime(segment.getStart());
            String endTime = formatSRTTime(segment.getEnd());
            
            // SRTエントリを追加
            srtContent.append(subtitleIndex).append("\n");
            srtContent.append(startTime).append(" --> ").append(endTime).append("\n");
            srtContent.append(translatedText).append("\n");
            srtContent.append("\n");
            
            subtitleIndex++;
        }
        
        // ファイルに書き込み
        Files.writeString(srtFilePath, srtContent.toString());
        
        logger.info("SRTファイルを生成しました: {} ({} エントリ)", srtFilePath, subtitleIndex - 1);
        
        return srtFilePath;
    }
    
    /**
     * タイムスタンプをSRT形式（HH:MM:SS,mmm）に変換
     * @param seconds 秒数
     * @return SRT形式のタイムスタンプ
     */
    private String formatSRTTime(double seconds) {
        int hours = (int) (seconds / 3600);
        int minutes = (int) ((seconds % 3600) / 60);
        int secs = (int) (seconds % 60);
        int millis = (int) ((seconds % 1) * 1000);
        
        return String.format("%02d:%02d:%02d,%03d", hours, minutes, secs, millis);
    }
    
    /**
     * 元の言語のSRTファイルを生成（翻訳なし）
     * @param videoId 動画ID
     * @param segments 文字起こしセグメント
     * @param sourceLang ソース言語コード
     * @return 生成されたSRTファイルのパス
     */
    public Path generateOriginalSRT(String videoId, List<GeminiService.Segment> segments, 
                                    String sourceLang) throws IOException {
        
        // 字幕ディレクトリを作成
        Path subtitlePath = Paths.get(subtitleDir);
        if (!Files.exists(subtitlePath)) {
            Files.createDirectories(subtitlePath);
        }
        
        // SRTファイルのパス
        Path srtFilePath = subtitlePath.resolve(videoId + "_" + sourceLang + ".srt");
        
        logger.info("元の言語のSRTファイルを生成中: {} ({})", srtFilePath, sourceLang);
        
        StringBuilder srtContent = new StringBuilder();
        int subtitleIndex = 1;
        
        for (GeminiService.Segment segment : segments) {
            // タイムスタンプをSRT形式に変換
            String startTime = formatSRTTime(segment.getStart());
            String endTime = formatSRTTime(segment.getEnd());
            
            // SRTエントリを追加
            srtContent.append(subtitleIndex).append("\n");
            srtContent.append(startTime).append(" --> ").append(endTime).append("\n");
            srtContent.append(segment.getText()).append("\n");
            srtContent.append("\n");
            
            subtitleIndex++;
        }
        
        // ファイルに書き込み
        Files.writeString(srtFilePath, srtContent.toString());
        
        logger.info("SRTファイルを生成しました: {} ({} エントリ)", srtFilePath, subtitleIndex - 1);
        
        return srtFilePath;
    }
}

