package com.example.backend;

import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class VideoStatusService {
    
    // 処理状況を保存するマップ（実際の実装ではデータベースを使用）
    private final Map<String, VideoStatus> statusMap = new ConcurrentHashMap<>();
    
    public void setStatus(String videoId, String status, int progress) {
        VideoStatus videoStatus = statusMap.getOrDefault(videoId, new VideoStatus());
        videoStatus.setStatus(status);
        videoStatus.setProgress(progress);
        statusMap.put(videoId, videoStatus);
    }
    
    public VideoStatus getStatus(String videoId) {
        return statusMap.getOrDefault(videoId, new VideoStatus());
    }
    
    public void setVideoUrl(String videoId, String videoUrl) {
        VideoStatus videoStatus = statusMap.getOrDefault(videoId, new VideoStatus());
        videoStatus.setVideoUrl(videoUrl);
        statusMap.put(videoId, videoStatus);
    }
    
    public void addSubtitle(String videoId, String lang, String url, String label) {
        VideoStatus videoStatus = statusMap.getOrDefault(videoId, new VideoStatus());
        videoStatus.addSubtitle(lang, url, label);
        statusMap.put(videoId, videoStatus);
    }
    
    public static class VideoStatus {
        private String status = "processing";
        private int progress = 0;
        private String videoUrl;
        private java.util.List<SubtitleInfo> subtitles = new java.util.ArrayList<>();
        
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
        
        public String getVideoUrl() {
            return videoUrl;
        }
        
        public void setVideoUrl(String videoUrl) {
            this.videoUrl = videoUrl;
        }
        
        public java.util.List<SubtitleInfo> getSubtitles() {
            return subtitles;
        }
        
        public void addSubtitle(String lang, String url, String label) {
            SubtitleInfo subtitle = new SubtitleInfo();
            subtitle.setLang(lang);
            subtitle.setUrl(url);
            subtitle.setLabel(label);
            subtitles.add(subtitle);
        }
        
        public static class SubtitleInfo {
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
}

