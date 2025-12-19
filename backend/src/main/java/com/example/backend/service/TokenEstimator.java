package com.example.backend.service;

import java.util.List;

import org.springframework.stereotype.Component;

/**
 * Gemini APIのトークン数を推定するクラス
 * 日本語：1文字 ≒ 1トークン（安全側）
 */
@Component
public class TokenEstimator {
    
    // 日本語：1文字 ≒ 1トークン（安全側）
    private static final double TOKEN_PER_CHAR = 1.0;
    
    // プロンプト固定文（翻訳指示など）
    private static final int SYSTEM_PROMPT_TOKENS = 200;
    
    /**
     * テキストのトークン数を推定
     * @param inputText 入力テキスト
     * @return 推定トークン数（入力 + 出力 + システムプロンプト）
     */
    public long estimateTokens(String inputText) {
        if (inputText == null || inputText.isEmpty()) {
            return SYSTEM_PROMPT_TOKENS;
        }
        
        long inputTokens = Math.round(inputText.length() * TOKEN_PER_CHAR);
        long outputTokens = inputTokens; // 翻訳はほぼ同量
        return inputTokens + outputTokens + SYSTEM_PROMPT_TOKENS;
    }
    
    /**
     * 音声ファイルのトークン数を推定（文字起こし用）
     * 音声ファイルの場合は、推定が難しいため、より安全側の値を返す
     * @param audioFileSizeBytes 音声ファイルサイズ（バイト）
     * @return 推定トークン数
     */
    public long estimateTokensForAudio(long audioFileSizeBytes) {
        // 音声ファイルの場合は、ファイルサイズから大まかに推定
        // 1MBあたり約10,000トークンと仮定（安全側）
        long estimatedTokens = Math.round(audioFileSizeBytes / 1024.0 / 1024.0 * 10000);
        return estimatedTokens + SYSTEM_PROMPT_TOKENS;
    }
    
    /**
     * 複数のテキストの合計トークン数を推定
     * @param texts テキストのリスト
     * @return 推定トークン数
     */
    public long estimateTokensForBatch(List<String> texts) {
        if (texts == null || texts.isEmpty()) {
            return SYSTEM_PROMPT_TOKENS;
        }
        
        long totalInputTokens = 0;
        for (String text : texts) {
            if (text != null && !text.isEmpty()) {
                totalInputTokens += Math.round(text.length() * TOKEN_PER_CHAR);
            }
        }
        
        long outputTokens = totalInputTokens; // 翻訳はほぼ同量
        return totalInputTokens + outputTokens + SYSTEM_PROMPT_TOKENS;
    }
}

