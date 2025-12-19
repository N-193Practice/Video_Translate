package com.example.backend.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import com.example.backend.service.VideoStatusService;

@RestController
public class VideoStatusController {
    
    @Autowired
    private VideoStatusService statusService;
    
    @GetMapping("/status/{videoId}")
    public ResponseEntity<?> getStatus(@PathVariable String videoId) {
        VideoStatusService.VideoStatus status = statusService.getStatus(videoId);
        
        if (status.getStatus() == null || status.getStatus().isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        
        StatusResponse response = new StatusResponse();
        response.setStatus(status.getStatus());
        response.setProgress(status.getProgress());
        response.setErrorMessage(status.getErrorMessage());
        
        return ResponseEntity.ok(response);
    }
    
    @GetMapping("/video/{videoId}")
    public ResponseEntity<?> getVideo(@PathVariable String videoId) {
        VideoStatusService.VideoStatus status = statusService.getStatus(videoId);
        
        if (status.getVideoUrl() == null || status.getVideoUrl().isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        
        VideoResponse response = new VideoResponse();
        response.setVideoUrl(status.getVideoUrl());
        response.setSubtitles(status.getSubtitles().stream()
            .map(sub -> {
                SubtitleResponse subResponse = new SubtitleResponse();
                subResponse.setLang(sub.getLang());
                subResponse.setUrl(sub.getUrl());
                subResponse.setLabel(sub.getLabel());
                return subResponse;
            })
            .toList());
        
        return ResponseEntity.ok(response);
    }
    
    // レスポンス用のクラス
    public static class StatusResponse {
        private String status;
        private int progress;
        private String errorMessage;
        
        public String getStatus() {
            return status;
        }
        
        public void setStatus(String status) {
            this.status = status;
        }
        
        public int getProgress() {
            return progress;
        }
        
        public void setProgress(int progress) {
            this.progress = progress;
        }
        
        public String getErrorMessage() {
            return errorMessage;
        }
        
        public void setErrorMessage(String errorMessage) {
            this.errorMessage = errorMessage;
        }
    }
    
    public static class VideoResponse {
        private String videoUrl;
        private java.util.List<SubtitleResponse> subtitles;
        
        public String getVideoUrl() {
            return videoUrl;
        }
        
        public void setVideoUrl(String videoUrl) {
            this.videoUrl = videoUrl;
        }
        
        public java.util.List<SubtitleResponse> getSubtitles() {
            return subtitles;
        }
        
        public void setSubtitles(java.util.List<SubtitleResponse> subtitles) {
            this.subtitles = subtitles;
        }
    }
    
    public static class SubtitleResponse {
        private String lang;
        private String url;
        private String label;
        
        public String getLang() {
            return lang;
        }
        
        public void setLang(String lang) {
            this.lang = lang;
        }
        
        public String getUrl() {
            return url;
        }
        
        public void setUrl(String url) {
            this.url = url;
        }
        
        public String getLabel() {
            return label;
        }
        
        public void setLabel(String label) {
            this.label = label;
        }
    }
}

