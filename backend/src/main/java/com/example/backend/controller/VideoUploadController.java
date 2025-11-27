package com.example.backend.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import com.example.backend.service.VideoStatusService;
import com.example.backend.service.VideoFileService;
import com.example.backend.service.VideoProcessingService;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.UUID;

@RestController
public class VideoUploadController {
    
    private static final Logger logger = LoggerFactory.getLogger(VideoUploadController.class);
    
    @Value("${app.base-url:http://localhost:8080}")
    private String baseUrl;
    
    @Autowired
    private VideoStatusService statusService;
    
    @Autowired
    private VideoFileService videoFileService;
    
    @Autowired
    private VideoProcessingService videoProcessingService;

    @PostMapping("/upload")
    public ResponseEntity<?> uploadVideo(
            @RequestParam("video") MultipartFile video,
            @RequestParam("langs") List<String> langs) {
        
        try {
            // バリデーション
            if (video.isEmpty()) {
                return ResponseEntity.badRequest()
                    .body("動画ファイルが空です");
            }
            
            if (langs == null || langs.isEmpty()) {
                return ResponseEntity.badRequest()
                    .body("翻訳言語が指定されていません");
            }

            // ファイル情報をログに出力
            logger.info("受信したファイル: {}, サイズ: {} bytes, 翻訳言語: {}", 
                video.getOriginalFilename(), video.getSize(), langs);

            // 動画IDを生成
            String videoId = UUID.randomUUID().toString();
            
            // 動画ファイルを保存
            String videoFilePath = videoFileService.saveVideo(videoId, video);
            
            // データベースに動画情報を保存
            statusService.createVideo(videoId, video.getOriginalFilename(), video.getSize());
            statusService.setVideoFilePath(videoId, videoFilePath);
            statusService.setVideoUrl(videoId, baseUrl + "/videos/" + videoId);
            
            // 動画処理を非同期で開始（FFmpeg → Whisper → 翻訳 → SRT生成）
            Path videoPath = Paths.get(videoFilePath);
            videoProcessingService.processVideo(videoId, videoPath, langs);
            
            // レスポンスデータ
            UploadResponse response = new UploadResponse();
            response.setVideoId(videoId);
            response.setMessage("動画のアップロードが完了しました");
            response.setStatus("processing");
            
            return ResponseEntity.ok(response);
            
        } catch (RuntimeException | java.io.IOException e) {
            logger.error("アップロードエラー", e);
            return ResponseEntity.internalServerError()
                .body("アップロード処理中にエラーが発生しました: " + e.getMessage());
        }
    }
    

    // レスポンス用の内部クラス
    public static class UploadResponse {
        private String videoId;
        private String message;
        private String status;

        public String getVideoId() {
            return videoId;
        }

        public void setVideoId(String videoId) {
            this.videoId = videoId;
        }

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }

        public String getStatus() {
            return status;
        }

        public void setStatus(String status) {
            this.status = status;
        }
    }
}

