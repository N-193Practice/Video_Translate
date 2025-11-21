"use client";

import { useEffect, useState } from "react";
import { useRouter, useSearchParams } from "next/navigation";
import VideoPlayer from "@/components/VideoPlayer";
import Loading from "@/components/Loading";

interface VideoData {
  videoUrl: string;
  subtitles: Array<{
    lang: string;
    url: string;
    label: string;
  }>;
}

export default function PlayerPage() {
  const router = useRouter();
  const searchParams = useSearchParams();
  const videoId = searchParams.get("videoId");
  const [videoData, setVideoData] = useState<VideoData | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!videoId) {
      router.push("/");
      return;
    }

    const fetchVideoData = async () => {
      try {
        const response = await fetch(`http://localhost:8080/video/${videoId}`);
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
      </div>
    </div>
  );
}

