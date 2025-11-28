package com.example.backend.controller;

import com.example.backend.service.VideoEmbeddingService;
import com.example.backend.service.VideoFileService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@RestController
public class VideoFileController {
    
    private static final Logger logger = LoggerFactory.getLogger(VideoFileController.class);
    
    @Autowired
    private VideoFileService videoFileService;
    
    @Autowired
    private VideoEmbeddingService videoEmbeddingService;
    
    /**
     * 動画ファイルを配信
     */
    @GetMapping("/videos/{videoId}")
    public ResponseEntity<Resource> getVideo(@PathVariable String videoId) {
        try {
            Path videoPath = videoFileService.getVideoPath(videoId);
            
            if (!Files.exists(videoPath)) {
                logger.warn("動画ファイルが見つかりません: {}", videoPath);
                return ResponseEntity.notFound().build();
            }
            
            Resource resource = new FileSystemResource(videoPath);
            String contentType = determineContentType(videoPath);
            
            return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + videoPath.getFileName() + "\"")
                .body(resource);
                
        } catch (Exception e) {
            logger.error("動画ファイルの取得エラー: {}", videoId, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
    
    /**
     * 字幕ファイルを配信（SRTをVTT形式に変換）
     */
    @GetMapping("/subtitles/{videoId}_{lang}.vtt")
    public ResponseEntity<String> getSubtitle(
            @PathVariable String videoId,
            @PathVariable String lang) {
        try {
            // SRTファイルのパスを取得（.srtファイルを探す）
            Path srtPath = videoFileService.getSubtitlePath(videoId, lang)
                .getParent()
                .resolve(videoId + "_" + lang + ".srt");
            
            if (!Files.exists(srtPath)) {
                logger.warn("字幕ファイルが見つかりません: {}", srtPath);
                return ResponseEntity.notFound().build();
            }
            
            // SRTファイルを読み込む
            String srtContent = Files.readString(srtPath);
            
            // SRTをVTT形式に変換
            String vttContent = convertSRTtoVTT(srtContent);
            
            return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/vtt"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + videoId + "_" + lang + ".vtt\"")
                .body(vttContent);
                
        } catch (Exception e) {
            logger.error("字幕ファイルの取得エラー: {} - {}", videoId, lang, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
    
    /**
     * SRT形式をVTT形式に変換
     * SRT: HH:MM:SS,mmm
     * VTT: HH:MM:SS.mmm (ピリオド) + WEBVTTヘッダー
     */
    private String convertSRTtoVTT(String srtContent) {
        StringBuilder vtt = new StringBuilder();
        vtt.append("WEBVTT\n\n");
        
        // SRTの各行を処理
        String[] lines = srtContent.split("\n");
        boolean inSubtitleBlock = false;
        StringBuilder subtitleBlock = new StringBuilder();
        
        for (String line : lines) {
            line = line.trim();
            
            if (line.isEmpty()) {
                if (inSubtitleBlock && subtitleBlock.length() > 0) {
                    // タイムスタンプ行を変換（カンマをピリオドに）
                    String block = subtitleBlock.toString();
                    block = block.replaceAll("(\\d{2}:\\d{2}:\\d{2}),(\\d{3})", "$1.$2");
                    vtt.append(block).append("\n\n");
                    subtitleBlock.setLength(0);
                    inSubtitleBlock = false;
                }
                continue;
            }
            
            // 数字のみの行（字幕インデックス）はスキップ
            if (line.matches("^\\d+$")) {
                inSubtitleBlock = true;
                continue;
            }
            
            // タイムスタンプ行（-->を含む）
            if (line.contains("-->")) {
                subtitleBlock.append(line);
                continue;
            }
            
            // テキスト行
            if (inSubtitleBlock) {
                if (subtitleBlock.length() > 0) {
                    subtitleBlock.append("\n");
                }
                subtitleBlock.append(line);
            }
        }
        
        // 最後のブロックを処理
        if (inSubtitleBlock && subtitleBlock.length() > 0) {
            String block = subtitleBlock.toString();
            block = block.replaceAll("(\\d{2}:\\d{2}:\\d{2}),(\\d{3})", "$1.$2");
            vtt.append(block).append("\n");
        }
        
        return vtt.toString();
    }
    
    /**
     * 字幕が埋め込まれた動画を生成してダウンロード
     */
    @GetMapping("/videos/{videoId}/download/{lang}")
    public ResponseEntity<Resource> downloadVideoWithSubtitle(
            @PathVariable String videoId,
            @PathVariable String lang) {
        try {
            // 既に埋め込み動画が存在するか確認
            Path embeddedVideoPath = videoEmbeddingService.getEmbeddedVideoPath(videoId, lang);
            
            if (embeddedVideoPath == null || !Files.exists(embeddedVideoPath)) {
                // 字幕トラック追加動画が存在しない場合は生成
                logger.info("字幕トラック追加動画を生成中: videoId={}, lang={}", videoId, lang);
                embeddedVideoPath = videoEmbeddingService.embedSubtitle(videoId, lang);
            }
            
            Resource resource = new FileSystemResource(embeddedVideoPath);
            String contentType = determineContentType(embeddedVideoPath);
            String filename = videoId + "_" + lang + getFileExtension(embeddedVideoPath);
            
            return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .header("Access-Control-Expose-Headers", "Content-Disposition")
                .body(resource);
                
        } catch (IOException | InterruptedException e) {
            logger.error("字幕埋め込み動画の生成/ダウンロードエラー: {} - {}", videoId, lang, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
    
    /**
     * ファイル拡張子を取得
     */
    private String getFileExtension(Path filePath) {
        String filename = filePath.getFileName().toString();
        int lastDot = filename.lastIndexOf(".");
        return lastDot > 0 ? filename.substring(lastDot) : "";
    }
    
    /**
     * ファイル拡張子からContent-Typeを判定
     */
    private String determineContentType(Path filePath) {
        String filename = filePath.getFileName().toString().toLowerCase();
        
        if (filename.endsWith(".mp4")) {
            return "video/mp4";
        } else if (filename.endsWith(".webm")) {
            return "video/webm";
        } else if (filename.endsWith(".mov")) {
            return "video/quicktime";
        } else if (filename.endsWith(".avi")) {
            return "video/x-msvideo";
        } else if (filename.endsWith(".mkv")) {
            return "video/x-matroska";
        } else {
            return "video/mp4"; // デフォルト
        }
    }
}

