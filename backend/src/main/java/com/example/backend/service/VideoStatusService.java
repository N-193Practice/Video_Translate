package com.example.backend.service;

import com.example.backend.entity.Subtitle;
import com.example.backend.entity.Video;
import com.example.backend.repository.VideoRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.stream.Collectors;

@Service
@Transactional
public class VideoStatusService {
    
    @Autowired
    private VideoRepository videoRepository;
    
    public void setStatus(String videoId, String status, int progress) {
        Video video = getOrCreateVideo(videoId);
        video.setStatus(status);
        video.setProgress(progress);
        videoRepository.save(video);
    }
    
    public VideoStatus getStatus(String videoId) {
        Optional<Video> videoOpt = videoRepository.findById(videoId);
        if (videoOpt.isEmpty()) {
            return new VideoStatus();
        }
        
        Video video = videoOpt.get();
        VideoStatus status = new VideoStatus();
        status.setStatus(video.getStatus());
        status.setProgress(video.getProgress());
        status.setVideoUrl(video.getVideoUrl());
        status.setSubtitles(video.getSubtitles().stream()
            .map(sub -> {
                VideoStatus.SubtitleInfo info = new VideoStatus.SubtitleInfo();
                info.setLang(sub.getLang());
                info.setUrl(sub.getSubtitleUrl());
                info.setLabel(sub.getLabel());
                return info;
            })
            .collect(Collectors.toList()));
        return status;
    }
    
    public void setVideoUrl(String videoId, String videoUrl) {
        Video video = getOrCreateVideo(videoId);
        video.setVideoUrl(videoUrl);
        videoRepository.save(video);
    }
    
    public void setVideoFilePath(String videoId, String filePath) {
        Video video = getOrCreateVideo(videoId);
        video.setVideoFilePath(filePath);
        videoRepository.save(video);
    }
    
    public void addSubtitle(String videoId, String lang, String url, String label) {
        Video video = getOrCreateVideo(videoId);
        
        // 既存の字幕をチェック（同じ言語が既にある場合は更新）
        Optional<Subtitle> existingSub = video.getSubtitles().stream()
            .filter(sub -> sub.getLang().equals(lang))
            .findFirst();
        
        if (existingSub.isPresent()) {
            Subtitle sub = existingSub.get();
            sub.setSubtitleUrl(url);
            sub.setLabel(label);
        } else {
            Subtitle subtitle = new Subtitle();
            subtitle.setVideo(video);
            subtitle.setLang(lang);
            subtitle.setLabel(label);
            subtitle.setSubtitleUrl(url);
            video.getSubtitles().add(subtitle);
        }
        
        videoRepository.save(video);
    }
    
    public void setSubtitleFilePath(String videoId, String lang, String filePath) {
        Video video = getOrCreateVideo(videoId);
        video.getSubtitles().stream()
            .filter(sub -> sub.getLang().equals(lang))
            .findFirst()
            .ifPresent(sub -> {
                sub.setSubtitleFilePath(filePath);
                videoRepository.save(video);
            });
    }
    
    public Video createVideo(String videoId, String originalFilename, Long fileSize) {
        Video video = new Video();
        video.setId(videoId);
        video.setOriginalFilename(originalFilename);
        video.setFileSize(fileSize);
        video.setStatus("processing");
        video.setProgress(0);
        return videoRepository.save(video);
    }
    
    private Video getOrCreateVideo(String videoId) {
        return videoRepository.findById(videoId)
            .orElseGet(() -> {
                Video video = new Video();
                video.setId(videoId);
                video.setStatus("processing");
                video.setProgress(0);
                return videoRepository.save(video);
            });
    }
    
    // DTOクラス（APIレスポンス用）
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
        
        public void setSubtitles(java.util.List<SubtitleInfo> subtitles) {
            this.subtitles = subtitles;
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

