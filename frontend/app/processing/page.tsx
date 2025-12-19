"use client";

import { useEffect, useState, Suspense } from "react";
import { useRouter, useSearchParams } from "next/navigation";
import Loading from "@/components/Loading";
import { apiUrl } from "@/lib/api";

function ProcessingContent() {
  const router = useRouter();
  const searchParams = useSearchParams();
  const [status, setStatus] = useState("processing");
  const [progress, setProgress] = useState(0);
  const [errorMessage, setErrorMessage] = useState<string | null>(null);
  const videoId = searchParams.get("videoId");

  useEffect(() => {
    if (!videoId) {
      router.push("/");
      return;
    }

    // バックエンドの処理状況をポーリング
    const checkStatus = async () => {
      try {
        const response = await fetch(apiUrl(`/status/${videoId}`));
        if (!response.ok) throw new Error("Status check failed");

        const data = await response.json();
        setProgress(data.progress || 0);

        if (data.status === "completed") {
          setStatus("completed");
          // 再生ページにリダイレクト
          setTimeout(() => {
            router.push(`/player?videoId=${videoId}`);
          }, 1500);
        } else if (data.status === "error") {
          setStatus("error");
          setErrorMessage(data.errorMessage || "処理中にエラーが発生しました");
        }
      } catch (error) {
        console.error("Status check error:", error);
        setStatus("error");
      }
    };

    // 初回チェック
    checkStatus();

    // 2秒ごとにチェック（より頻繁に更新）
    const interval = setInterval(checkStatus, 2000);

    return () => clearInterval(interval);
  }, [videoId, router]);

  return (
    <div className="processing-page">
      <div className="processing-content">
        <h1 className="page-title">動画を処理中です</h1>
        {status === "processing" && (
          <>
            <Loading message="翻訳と字幕生成を実行しています..." />
            {progress > 0 && (
              <div className="progress-bar">
                <div
                  className="progress-fill"
                  style={{ width: `${progress}%` }}
                ></div>
              </div>
            )}
            <p className="progress-text">{progress}% 完了</p>
          </>
        )}
        {status === "completed" && (
          <div className="status-message success">
            <p>処理が完了しました！</p>
            <p>再生ページに移動します...</p>
          </div>
        )}
        {status === "error" && (
          <div className="status-message error">
            <p className="error-title">処理中にエラーが発生しました</p>
            {errorMessage && (
              <p className="error-detail">{errorMessage}</p>
            )}
            <button
              className="back-button"
              onClick={() => router.push("/")}
            >
              トップページに戻る
            </button>
          </div>
        )}
      </div>
    </div>
  );
}

export default function ProcessingPage() {
  return (
    <Suspense fallback={
      <div className="processing-page">
        <div className="processing-content">
          <Loading message="読み込み中..." />
        </div>
      </div>
    }>
      <ProcessingContent />
    </Suspense>
  );
}

