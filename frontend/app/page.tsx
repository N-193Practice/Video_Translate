"use client";

import { useState } from "react";
import { useRouter } from "next/navigation";
import VideoUpload from "@/components/VideoUpload";
import LanguageSelector from "@/components/LanguageSelector";
import UploadButton from "@/components/UploadButton";

export default function Home() {
  const router = useRouter();
  const [file, setFile] = useState<File | null>(null);
  const [langs, setLangs] = useState<string[]>([]);
  const [loading, setLoading] = useState(false);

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

    const form = new FormData();
    form.append("video", file);
    langs.forEach((l) => form.append("langs", l));

    try {
      const res = await fetch("http://localhost:8080/upload", {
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
        errorMessage = "バックエンドサーバーに接続できません。\nバックエンドが起動しているか確認してください。\n(http://localhost:8080)";
      } else if (err instanceof Error) {
        errorMessage = `エラー: ${err.message}`;
      }
      
      alert(errorMessage);
      setLoading(false);
    }
  };

  return (
    <div className="home-container">
      <h1 className="home-title">多言語字幕生成アプリ</h1>

      <VideoUpload onFileSelect={setFile} selectedFile={file} />

      <LanguageSelector
        selectedLanguages={langs}
        onLanguageToggle={toggleLanguage}
      />

      <UploadButton onClick={handleUpload} loading={loading} />
    </div>
  );
}
