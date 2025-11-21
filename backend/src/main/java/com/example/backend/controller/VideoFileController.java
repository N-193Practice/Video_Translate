package com.example.backend.controller;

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

import java.nio.file.Files;
import java.nio.file.Path;

@RestController
@CrossOrigin(origins = "http://localhost:3000")
public class VideoFileController {
    
    private static final Logger logger = LoggerFactory.getLogger(VideoFileController.class);
    
    @Autowired
    private VideoFileService videoFileService;
    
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
     * 字幕ファイルを配信
     */
    @GetMapping("/subtitles/{videoId}_{lang}.vtt")
    public ResponseEntity<Resource> getSubtitle(
            @PathVariable String videoId,
            @PathVariable String lang) {
        try {
            Path subtitlePath = videoFileService.getSubtitlePath(videoId, lang);
            
            if (!Files.exists(subtitlePath)) {
                logger.warn("字幕ファイルが見つかりません: {}", subtitlePath);
                return ResponseEntity.notFound().build();
            }
            
            Resource resource = new FileSystemResource(subtitlePath);
            
            return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/vtt"))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + subtitlePath.getFileName() + "\"")
                .body(resource);
                
        } catch (Exception e) {
            logger.error("字幕ファイルの取得エラー: {} - {}", videoId, lang, e);
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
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

