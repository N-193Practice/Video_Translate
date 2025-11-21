package com.example.backend;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.UUID;

@RestController
@CrossOrigin(origins = "http://localhost:3000")
public class VideoUploadController {
    
    @Autowired
    private VideoStatusService statusService;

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
            System.out.println("受信したファイル: " + video.getOriginalFilename());
            System.out.println("ファイルサイズ: " + video.getSize() + " bytes");
            System.out.println("翻訳言語: " + langs);

            // TODO: 実際の動画処理ロジックを実装
            // ここでは仮のレスポンスを返す
            String videoId = UUID.randomUUID().toString();
            
            // 処理状況を初期化
            statusService.setStatus(videoId, "processing", 0);
            
            // 非同期で処理をシミュレート（実際の実装では別スレッドで処理）
            simulateProcessing(videoId);
            
            // レスポンスデータ
            UploadResponse response = new UploadResponse();
            response.setVideoId(videoId);
            response.setMessage("動画のアップロードが完了しました");
            response.setStatus("processing");
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            System.err.println("アップロードエラー: " + e.getMessage());
            e.printStackTrace();
            return ResponseEntity.internalServerError()
                .body("アップロード処理中にエラーが発生しました: " + e.getMessage());
        }
    }
    
    // 処理をシミュレート（実際の実装では別スレッドで実行）
    private void simulateProcessing(String videoId) {
        // バックグラウンドで処理をシミュレート
        new Thread(() -> {
            try {
                // 処理中をシミュレート
                for (int i = 0; i <= 100; i += 20) {
                    Thread.sleep(1000); // 1秒待機
                    statusService.setStatus(videoId, "processing", i);
                }
                
                // 処理完了をシミュレート
                statusService.setStatus(videoId, "completed", 100);
                statusService.setVideoUrl(videoId, "http://localhost:8080/videos/" + videoId + ".mp4");
                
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

