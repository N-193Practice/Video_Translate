package com.example.backend.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@Service
public class VideoEmbeddingService {
    
    private static final Logger logger = LoggerFactory.getLogger(VideoEmbeddingService.class);
    
    @Value("${app.ffmpeg.path:ffmpeg}")
    private String ffmpegPath;
    
    @Value("${app.video.upload-dir:uploads/videos}")
    private String videoDir;
    
    @Value("${app.video.subtitle-dir:uploads/subtitles}")
    private String subtitleDir;
    
    @Value("${app.video.embedded-dir:uploads/embedded}")
    private String embeddedDir;
    
    @Autowired
    private VideoFileService videoFileService;
    
    /**
     * 字幕を動画に埋め込む（ハードコード）
     * @param videoId 動画ID
     * @param lang 字幕の言語コード
     * @return 字幕が埋め込まれた動画ファイルのパス
     */
    public Path embedSubtitle(String videoId, String lang) throws IOException, InterruptedException {
        // 元の動画ファイルのパスを取得
        Path videoPath = videoFileService.getVideoPath(videoId);
        if (!Files.exists(videoPath)) {
            throw new IOException("動画ファイルが見つかりません: " + videoPath);
        }
        
        // 字幕ファイルのパスを取得（SRT形式）
        Path subtitlePath = Paths.get(subtitleDir).resolve(videoId + "_" + lang + ".srt");
        if (!Files.exists(subtitlePath)) {
            throw new IOException("字幕ファイルが見つかりません: " + subtitlePath);
        }
        
        // 埋め込み動画保存ディレクトリを作成
        Path embeddedPath = Paths.get(embeddedDir);
        if (!Files.exists(embeddedPath)) {
            Files.createDirectories(embeddedPath);
        }
        
        // 出力ファイル名を生成
        String videoExtension = "";
        String videoFilename = videoPath.getFileName().toString();
        if (videoFilename.contains(".")) {
            videoExtension = videoFilename.substring(videoFilename.lastIndexOf("."));
        }
        Path outputVideoPath = embeddedPath.resolve(videoId + "_" + lang + videoExtension);
        
        logger.info("字幕埋め込みを開始: {} (字幕: {}) -> {}", videoPath, subtitlePath, outputVideoPath);
        
        // FFmpegコマンドを構築
        // 字幕を動画に焼き込む（subtitlesフィルターを使用）
        ProcessBuilder processBuilder = new ProcessBuilder(
            ffmpegPath,
            "-i", videoPath.toString(),
            "-vf", "subtitles=" + escapeSubtitlePath(subtitlePath.toString()) + ":force_style='FontSize=24,PrimaryColour=&Hffffff,OutlineColour=&H000000,Outline=2'",
            "-c:v", "libx264", // ビデオコーデック
            "-c:a", "copy", // 音声はそのままコピー
            "-y", // 上書き確認なし
            outputVideoPath.toString()
        );
        
        // プロセスを実行
        Process process = processBuilder.start();
        
        // エラー出力を読み取り（FFmpegはエラー出力に情報を出力する）
        StringBuilder errorLog = new StringBuilder();
        try (BufferedReader errorReader = new BufferedReader(
                new InputStreamReader(process.getErrorStream()))) {
            String line;
            while ((line = errorReader.readLine()) != null) {
                logger.debug("FFmpeg: {}", line);
                errorLog.append(line).append("\n");
            }
        }
        
        // プロセスの終了を待機
        int exitCode = process.waitFor();
        
        if (exitCode != 0) {
            String errorMessage = errorLog.toString();
            logger.error("FFmpegエラー (終了コード: {}): {}", exitCode, errorMessage);
            throw new IOException("FFmpeg処理が失敗しました。終了コード: " + exitCode + "\nエラー内容:\n" + errorMessage);
        }
        
        if (!Files.exists(outputVideoPath)) {
            throw new IOException("字幕埋め込み動画が生成されませんでした: " + outputVideoPath);
        }
        
        logger.info("字幕埋め込みが完了しました: {}", outputVideoPath);
        return outputVideoPath;
    }
    
    /**
     * 字幕ファイルパスをエスケープ（Windows/Unix対応）
     * FFmpegのsubtitlesフィルター用にパスをエスケープ
     */
    private String escapeSubtitlePath(String path) {
        // Windowsパスの場合、バックスラッシュをエスケープ
        String escaped = path.replace("\\", "\\\\");
        // コロンもエスケープ（Windowsのドライブ文字対策）
        escaped = escaped.replace(":", "\\:");
        return escaped;
    }
    
    /**
     * 字幕が埋め込まれた動画ファイルのパスを取得
     */
    public Path getEmbeddedVideoPath(String videoId, String lang) {
        Path embeddedPath = Paths.get(embeddedDir);
        
        // 拡張子を試行（一般的な動画形式）
        String[] extensions = {".mp4", ".mov", ".avi", ".webm", ".mkv"};
        for (String ext : extensions) {
            Path filePath = embeddedPath.resolve(videoId + "_" + lang + ext);
            if (Files.exists(filePath)) {
                return filePath;
            }
        }
        
        return null;
    }
    
    /**
     * 字幕が埋め込まれた動画ファイルが存在するか確認
     */
    public boolean embeddedVideoExists(String videoId, String lang) {
        Path path = getEmbeddedVideoPath(videoId, lang);
        return path != null && Files.exists(path);
    }
}


