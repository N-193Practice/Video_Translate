package com.example.backend.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

@Service
public class AudioExtractionService {
    
    private static final Logger logger = LoggerFactory.getLogger(AudioExtractionService.class);
    
    @Value("${app.ffmpeg.path:ffmpeg}")
    private String ffmpegPath;
    
    @Value("${app.video.audio-dir:uploads/audio}")
    private String audioDir;
    
    @Value("${app.ffmpeg.audio-format:mp3}")
    private String audioFormat;
    
    @Value("${app.ffmpeg.audio-quality:192k}")
    private String audioQuality;
    
    /**
     * 動画から音声を抽出
     * @param videoPath 動画ファイルのパス
     * @param videoId 動画ID
     * @return 抽出された音声ファイルのパス
     */
    public Path extractAudio(Path videoPath, String videoId) throws IOException, InterruptedException {
        // 音声保存ディレクトリを作成
        Path audioPath = Paths.get(audioDir);
        if (!Files.exists(audioPath)) {
            Files.createDirectories(audioPath);
        }
        
        // 音声ファイルのパス
        Path outputAudioPath = audioPath.resolve(videoId + "." + audioFormat);
        
        // FFmpegコマンドを構築
        ProcessBuilder processBuilder = new ProcessBuilder(
            ffmpegPath,
            "-i", videoPath.toString(),
            "-vn", // ビデオストリームを無効化
            "-acodec", "libmp3lame", // MP3エンコーダー
            "-ab", audioQuality, // 音声ビットレート
            "-ar", "44100", // サンプリングレート
            "-y", // 上書き確認なし
            outputAudioPath.toString()
        );
        
        logger.info("音声抽出を開始: {} -> {}", videoPath, outputAudioPath);
        
        // プロセスを実行
        Process process = processBuilder.start();
        
        // エラー出力を読み取り（FFmpegはエラー出力に情報を出力する）
        try (BufferedReader errorReader = new BufferedReader(
                new InputStreamReader(process.getErrorStream()))) {
            String line;
            while ((line = errorReader.readLine()) != null) {
                logger.debug("FFmpeg: {}", line);
            }
        }
        
        // プロセスの終了を待機
        int exitCode = process.waitFor();
        
        if (exitCode != 0) {
            throw new IOException("FFmpeg処理が失敗しました。終了コード: " + exitCode);
        }
        
        if (!Files.exists(outputAudioPath)) {
            throw new IOException("音声ファイルが生成されませんでした: " + outputAudioPath);
        }
        
        logger.info("音声抽出が完了しました: {}", outputAudioPath);
        return outputAudioPath;
    }
    
    /**
     * 音声ファイルの存在確認
     */
    public boolean audioExists(String videoId) {
        Path audioPath = Paths.get(audioDir).resolve(videoId + "." + audioFormat);
        return Files.exists(audioPath);
    }
    
    /**
     * 音声ファイルのパスを取得
     */
    public Path getAudioPath(String videoId) {
        return Paths.get(audioDir).resolve(videoId + "." + audioFormat);
    }
}

