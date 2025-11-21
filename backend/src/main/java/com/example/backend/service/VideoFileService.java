package com.example.backend.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;

@Service
public class VideoFileService {
    
    private static final Logger logger = LoggerFactory.getLogger(VideoFileService.class);
    
    @Value("${app.video.upload-dir:uploads/videos}")
    private String uploadDir;
    
    @Value("${app.video.subtitle-dir:uploads/subtitles}")
    private String subtitleDir;
    
    /**
     * 動画ファイルを保存
     */
    public String saveVideo(String videoId, MultipartFile videoFile) throws IOException {
        // アップロードディレクトリを作成
        Path uploadPath = Paths.get(uploadDir);
        if (!Files.exists(uploadPath)) {
            Files.createDirectories(uploadPath);
        }
        
        // ファイル名を生成（videoId + 元の拡張子）
        String originalFilename = videoFile.getOriginalFilename();
        String extension = "";
        if (originalFilename != null && originalFilename.contains(".")) {
            extension = originalFilename.substring(originalFilename.lastIndexOf("."));
        }
        String filename = videoId + extension;
        
        // ファイルを保存
        Path filePath = uploadPath.resolve(filename);
        Files.copy(videoFile.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);
        
        logger.info("動画ファイルを保存しました: {}", filePath);
        return filePath.toString();
    }
    
    /**
     * 動画ファイルのパスを取得
     */
    public Path getVideoPath(String videoId) {
        Path uploadPath = Paths.get(uploadDir);
        
        // 拡張子を試行（一般的な動画形式）
        String[] extensions = {".mp4", ".mov", ".avi", ".webm", ".mkv"};
        for (String ext : extensions) {
            Path filePath = uploadPath.resolve(videoId + ext);
            if (Files.exists(filePath)) {
                return filePath;
            }
        }
        
        // 拡張子が見つからない場合は、videoIdのみで検索
        return uploadPath.resolve(videoId);
    }
    
    /**
     * 字幕ファイルを保存
     */
    public String saveSubtitle(String videoId, String lang, String content) throws IOException {
        // 字幕ディレクトリを作成
        Path subtitlePath = Paths.get(subtitleDir);
        if (!Files.exists(subtitlePath)) {
            Files.createDirectories(subtitlePath);
        }
        
        // ファイル名を生成
        String filename = videoId + "_" + lang + ".vtt";
        Path filePath = subtitlePath.resolve(filename);
        
        // ファイルを保存
        Files.writeString(filePath, content);
        
        logger.info("字幕ファイルを保存しました: {}", filePath);
        return filePath.toString();
    }
    
    /**
     * 字幕ファイルのパスを取得
     */
    public Path getSubtitlePath(String videoId, String lang) {
        Path subtitlePath = Paths.get(subtitleDir);
        return subtitlePath.resolve(videoId + "_" + lang + ".vtt");
    }
}

