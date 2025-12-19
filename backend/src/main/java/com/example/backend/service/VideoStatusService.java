package com.example.backend.service;

import com.example.backend.entity.Subtitle;
import com.example.backend.entity.Video;
import com.example.backend.repository.VideoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.stream.Collectors;

@Service
@Transactional
public class VideoStatusService {
    
    private static final Logger logger = LoggerFactory.getLogger(VideoStatusService.class);
    
    @Autowired
    private VideoRepository videoRepository;
    
    public void setStatus(String videoId, String status, int progress) {
        setStatus(videoId, status, progress, null);
    }
    
    public void setStatus(String videoId, String status, int progress, String errorMessage) {
        try {
            Video video = getOrCreateVideo(videoId);
            video.setStatus(status);
            video.setProgress(progress);
            if (errorMessage != null) {
                video.setErrorMessage(errorMessage);
            }
            videoRepository.save(video);
            logger.debug("ステータス更新成功: videoId={}, status={}, progress={}, errorMessage={}", 
                videoId, status, progress, errorMessage);
        } catch (Exception e) {
            logger.error("ステータス更新エラー: videoId={}, status={}, progress={}", videoId, status, progress, e);
            throw e;
        }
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
        status.setErrorMessage(video.getErrorMessage());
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
        try {
            Video video = getOrCreateVideo(videoId);
            
            // 既存の字幕をチェック（同じ言語が既にある場合は更新）
            Optional<Subtitle> existingSub = video.getSubtitles().stream()
                .filter(sub -> sub.getLang().equals(lang))
                .findFirst();
            
            if (existingSub.isPresent()) {
                Subtitle sub = existingSub.get();
                sub.setSubtitleUrl(url);
                sub.setLabel(label);
                logger.debug("字幕更新: videoId={}, lang={}", videoId, lang);
            } else {
                Subtitle subtitle = new Subtitle();
                subtitle.setVideo(video);
                subtitle.setLang(lang);
                subtitle.setLabel(label);
                subtitle.setSubtitleUrl(url);
                video.getSubtitles().add(subtitle);
                logger.debug("字幕追加: videoId={}, lang={}", videoId, lang);
            }
            
            videoRepository.save(video);
        } catch (Exception e) {
            logger.error("字幕追加エラー: videoId={}, lang={}, url={}", videoId, lang, url, e);
            throw e;
        }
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
        try {
            Video video = new Video();
            video.setId(videoId);
            video.setOriginalFilename(originalFilename);
            video.setFileSize(fileSize);
            video.setStatus("processing");
            video.setProgress(0);
            Video saved = videoRepository.save(video);
            logger.info("動画レコード作成成功: videoId={}, filename={}, size={}", videoId, originalFilename, fileSize);
            return saved;
        } catch (Exception e) {
            logger.error("動画レコード作成エラー: videoId={}, filename={}, size={}", videoId, originalFilename, fileSize, e);
            throw e;
        }
    }
    
    private Video getOrCreateVideo(String videoId) {
        try {
            return videoRepository.findById(videoId)
                .orElseGet(() -> {
                    logger.warn("動画レコードが見つからないため、新規作成: videoId={}", videoId);
                    Video video = new Video();
                    video.setId(videoId);
                    video.setStatus("processing");
                    video.setProgress(0);
                    return videoRepository.save(video);
                });
        } catch (Exception e) {
            logger.error("動画レコード取得/作成エラー: videoId={}", videoId, e);
            throw e;
        }
    }
    
    // DTOクラス（APIレスポンス用）
    public static class VideoStatus {
        private String status = "processing";
        private int progress = 0;
        private String videoUrl;
        private String errorMessage;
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
        
        public String getErrorMessage() {
            return errorMessage;
        }
        
        public void setErrorMessage(String errorMessage) {
            this.errorMessage = errorMessage;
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

