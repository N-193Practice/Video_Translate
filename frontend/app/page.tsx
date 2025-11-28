"use client";

import { useState } from "react";
import { useRouter } from "next/navigation";
import VideoUpload from "@/components/VideoUpload";
import LanguageSelector from "@/components/LanguageSelector";
import UploadButton from "@/components/UploadButton";
import HelpModal from "@/components/HelpModal";
import { compressVideoToFile } from "@/lib/ffmpeg";
import { apiUrl } from "@/lib/api";

export default function Home() {
  const router = useRouter();
  const [file, setFile] = useState<File | null>(null);
  const [langs, setLangs] = useState<string[]>([]);
  const [loading, setLoading] = useState(false);
  const [compressing, setCompressing] = useState(false);
  const [compressProgress, setCompressProgress] = useState(0);

  const toggleLanguage = (lang: string) => {
    setLangs((prev) =>
      prev.includes(lang)
        ? prev.filter((l) => l !== lang)
        : [...prev, lang]
    );
  };

  const handleUpload = async () => {
    if (!file) {
      alert("動画ファイルを選択してください");
      return;
    }
    if (langs.length === 0) {
      alert("翻訳する言語を選択してください");
      return;
    }

    setLoading(true);
    setCompressing(true);
    setCompressProgress(0);

    try {
      let videoFile = file;

      // 動画を圧縮（ファイルサイズが大きい場合のみ）
      const fileSizeMB = file.size / 1024 / 1024;
      if (fileSizeMB > 10) { // 10MB以上の場合に圧縮
        console.log(`動画を圧縮中... (元のサイズ: ${fileSizeMB.toFixed(2)}MB)`);
        
        try {
          videoFile = await compressVideoToFile(file, {
            maxWidth: 1280,
            maxHeight: 720,
            bitrate: "2M",
            quality: 23,
            onProgress: (progress) => {
              setCompressProgress(progress);
            },
          });
          
          const compressedSizeMB = videoFile.size / 1024 / 1024;
          console.log(`圧縮完了: ${compressedSizeMB.toFixed(2)}MB (${((1 - videoFile.size / file.size) * 100).toFixed(1)}%削減)`);
        } catch (compressError) {
          console.error("圧縮エラー:", compressError);
          // 圧縮に失敗した場合は元のファイルを使用
          alert("動画の圧縮に失敗しました。元のファイルでアップロードを続行します。");
        }
      } else {
        console.log("ファイルサイズが小さいため、圧縮をスキップします");
      }

      setCompressing(false);

      // アップロード
      const form = new FormData();
      form.append("video", videoFile);
      langs.forEach((l) => form.append("langs", l));

      const res = await fetch(apiUrl("/upload"), {
        method: "POST",
        body: form,
      });

      if (!res.ok) {
        const errorText = await res.text();
        throw new Error(errorText || `HTTP error! status: ${res.status}`);
      }

      const data = await res.json();
      console.log("バックエンドからの返却:", data);

      // 処理中ページにリダイレクト
      const videoId = data.videoId || data.id || "unknown";
      router.push(`/processing?videoId=${videoId}`);
    } catch (err) {
      console.error("アップロードエラー:", err);
      
      // より詳細なエラーメッセージを表示
      let errorMessage = "アップロードに失敗しました";
      if (err instanceof TypeError && err.message.includes("fetch")) {
        const apiUrl = process.env.NEXT_PUBLIC_API_URL || "http://localhost:8080";
        errorMessage = `バックエンドサーバーに接続できません。\nバックエンドが起動しているか確認してください。\n(${apiUrl})`;
      } else if (err instanceof Error) {
        errorMessage = `エラー: ${err.message}`;
      }
      
      alert(errorMessage);
      setLoading(false);
      setCompressing(false);
    }
  };

  return (
    <div className="home-container">
      <HelpModal />
      <h1 className="home-title">多言語字幕生成アプリ</h1>

      <VideoUpload onFileSelect={setFile} selectedFile={file} />

      <LanguageSelector
        selectedLanguages={langs}
        onLanguageToggle={toggleLanguage}
      />

      {compressing && (
        <div className="compression-status">
          <p>動画を圧縮中... {Math.round(compressProgress * 100)}%</p>
          <div className="compression-progress-bar">
            <div 
              className="compression-progress-fill" 
              style={{ width: `${compressProgress * 100}%` }}
            ></div>
          </div>
        </div>
      )}

      <UploadButton onClick={handleUpload} loading={loading || compressing} />
    </div>
  );
}
