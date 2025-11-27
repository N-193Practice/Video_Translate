"use client";

import { useEffect, useState, Suspense } from "react";
import { useRouter, useSearchParams } from "next/navigation";
import VideoPlayer from "@/components/VideoPlayer";
import Loading from "@/components/Loading";
import { apiUrl } from "@/lib/api";

interface VideoData {
  videoUrl: string;
  subtitles: Array<{
    lang: string;
    url: string;
    label: string;
  }>;
}

function PlayerContent() {
  const router = useRouter();
  const searchParams = useSearchParams();
  const videoId = searchParams.get("videoId");
  const [videoData, setVideoData] = useState<VideoData | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [downloading, setDownloading] = useState<string | null>(null);

  useEffect(() => {
    if (!videoId) {
      router.push("/");
      return;
    }

    const fetchVideoData = async () => {
      try {
        const response = await fetch(apiUrl(`/video/${videoId}`));
        if (!response.ok) throw new Error("Failed to fetch video data");

        const data = await response.json();
        setVideoData({
          videoUrl: data.videoUrl,
          subtitles: data.subtitles || [],
        });
      } catch (err) {
        console.error("Error fetching video:", err);
        setError("動画データの取得に失敗しました");
      } finally {
        setLoading(false);
      }
    };

    fetchVideoData();
  }, [videoId, router]);

  if (loading) {
    return (
      <div className="player-page">
        <Loading message="動画を読み込み中..." />
      </div>
    );
  }

  if (error || !videoData) {
    return (
      <div className="player-page">
        <div className="error-message">
          <p>{error || "動画が見つかりませんでした"}</p>
          <button className="back-button" onClick={() => router.push("/")}>
            トップページに戻る
          </button>
        </div>
      </div>
    );
  }

  return (
    <div className="player-page">
      <div className="player-header">
        <h1 className="page-title">動画再生</h1>
        <button className="back-button" onClick={() => router.push("/")}>
          トップページに戻る
        </button>
      </div>
      <div className="player-content">
        <VideoPlayer videoUrl={videoData.videoUrl} subtitles={videoData.subtitles} />
        
        {/* ダウンロードセクション */}
        {videoData.subtitles.length > 0 && (
          <div className="download-section">
            <h2 className="download-title">字幕付き動画をダウンロード</h2>
            <div className="download-buttons">
              {videoData.subtitles.map((subtitle) => (
                <button
                  key={subtitle.lang}
                  onClick={() => handleDownload(videoId!, subtitle.lang)}
                  disabled={downloading === subtitle.lang}
                  className="download-button"
                >
                  {downloading === subtitle.lang ? (
                    <>
                      <span className="download-spinner"></span>
                      生成中...
                    </>
                  ) : (
                    <>
                      <svg width="20" height="20" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2">
                        <path d="M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4"></path>
                        <polyline points="7 10 12 15 17 10"></polyline>
                        <line x1="12" y1="15" x2="12" y2="3"></line>
                      </svg>
                      {subtitle.label}でダウンロード
                    </>
                  )}
                </button>
              ))}
            </div>
            <p className="download-note">
              ※ 字幕が動画に埋め込まれたファイルをダウンロードします。生成には数秒かかる場合があります。
            </p>
          </div>
        )}
      </div>
    </div>
  );
  
  async function handleDownload(videoId: string, lang: string) {
    setDownloading(lang);
    try {
      const response = await fetch(apiUrl(`/videos/${videoId}/download/${lang}`));
      if (!response.ok) {
        throw new Error("ダウンロードに失敗しました");
      }
      
      // レスポンスからファイル名を取得
      const contentDisposition = response.headers.get("Content-Disposition");
      let filename = `${videoId}_${lang}.mp4`;
      if (contentDisposition) {
        const filenameMatch = contentDisposition.match(/filename="(.+)"/);
        if (filenameMatch) {
          filename = filenameMatch[1];
        }
      }
      
      // Blobとして取得してダウンロード
      const blob = await response.blob();
      const url = window.URL.createObjectURL(blob);
      const a = document.createElement("a");
      a.href = url;
      a.download = filename;
      document.body.appendChild(a);
      a.click();
      window.URL.revokeObjectURL(url);
      document.body.removeChild(a);
    } catch (err) {
      console.error("Download error:", err);
      alert("ダウンロードに失敗しました。しばらく待ってから再度お試しください。");
    } finally {
      setDownloading(null);
    }
  }
}

export default function PlayerPage() {
  return (
    <Suspense fallback={
      <div className="player-page">
        <Loading message="動画を読み込み中..." />
      </div>
    }>
      <PlayerContent />
    </Suspense>
  );
}

