package com.example.backend.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import com.example.backend.service.VideoStatusService;
import com.example.backend.service.VideoFileService;

import java.util.List;
import java.util.UUID;

@RestController
@CrossOrigin(origins = "http://localhost:3000")
public class VideoUploadController {
    
    private static final Logger logger = LoggerFactory.getLogger(VideoUploadController.class);
    
    @Autowired
    private VideoStatusService statusService;
    
    @Autowired
    private VideoFileService videoFileService;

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
            statusService.setVideoUrl(videoId, "http://localhost:8080/videos/" + videoId);
            
            // TODO: 実際の動画処理ロジックを実装（音声抽出、文字起こし、翻訳、字幕生成）
            // ここでは仮の処理をシミュレート
            
            // 非同期で処理をシミュレート（実際の実装では別スレッドで処理）
            simulateProcessing(videoId);
            
            // レスポンスデータ
            UploadResponse response = new UploadResponse();
            response.setVideoId(videoId);
            response.setMessage("動画のアップロードが完了しました");
            response.setStatus("processing");
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            logger.error("アップロードエラー", e);
            return ResponseEntity.internalServerError()
                .body("アップロード処理中にエラーが発生しました: " + e.getMessage());
        }
    }
    
    // 処理をシミュレート（実際の実装では別スレッドで実行）
    // 注意: これは一時的なシミュレーションコードです。本番環境では @Async や CompletableFuture を使用してください
    @SuppressWarnings("java:S2925") // ループ内のThread.sleep警告を抑制（シミュレーション処理のため）
    private void simulateProcessing(String videoId) {
        // バックグラウンドで処理をシミュレート
        new Thread(() -> {
            try {
                // 処理中をシミュレート
                int[] progressSteps = {0, 20, 40, 60, 80, 100};
                for (int progress : progressSteps) {
                    Thread.sleep(1000); // 1秒待機
                    statusService.setStatus(videoId, "processing", progress);
                }
                
                // 処理完了をシミュレート
                statusService.setStatus(videoId, "completed", 100);
                // videoUrlは既にアップロード時に設定済み
                
                // 仮の字幕データを追加
                statusService.addSubtitle(videoId, "ja", "http://localhost:8080/subtitles/" + videoId + "_ja.vtt", "日本語");
                statusService.addSubtitle(videoId, "en", "http://localhost:8080/subtitles/" + videoId + "_en.vtt", "英語");
                
            } catch (InterruptedException e) {
                statusService.setStatus(videoId, "error", 0);
                Thread.currentThread().interrupt();
            }
        }).start();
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

