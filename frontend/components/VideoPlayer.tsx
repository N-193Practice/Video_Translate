"use client";

import { useState, useRef, useEffect, useCallback } from "react";

interface VideoPlayerProps {
  videoUrl: string;
  subtitles?: Array<{
    lang: string;
    url: string;
    label: string;
  }>;
}

export default function VideoPlayer({ videoUrl, subtitles = [] }: VideoPlayerProps) {
  const videoRef = useRef<HTMLVideoElement>(null);
  const seekBarRef = useRef<HTMLDivElement>(null);
  const [selectedSubtitle, setSelectedSubtitle] = useState<string>("");
  const [isPlaying, setIsPlaying] = useState(false);
  const [currentTime, setCurrentTime] = useState(0);
  const [duration, setDuration] = useState(0);
  const [isDragging, setIsDragging] = useState(false);

  useEffect(() => {
    const video = videoRef.current;
    if (!video) return;

    const handlePlay = () => setIsPlaying(true);
    const handlePause = () => setIsPlaying(false);
    const handleTimeUpdate = () => {
      if (!isDragging) {
        setCurrentTime(video.currentTime);
      }
    };
    const handleLoadedMetadata = () => {
      // durationが正しく取得できない場合の対策
      if (video.duration === Infinity || isNaN(video.duration) || !isFinite(video.duration)) {
        // durationを再取得する裏技
        video.currentTime = Number.MAX_SAFE_INTEGER;
        video.ontimeupdate = () => {
          video.ontimeupdate = null;
          const actualDuration = video.duration;
          if (isFinite(actualDuration) && !isNaN(actualDuration)) {
            setDuration(actualDuration);
            video.currentTime = 0;
          }
        };
      } else {
        setDuration(video.duration);
      }
    };
    const handleDurationChange = () => {
      if (isFinite(video.duration) && !isNaN(video.duration)) {
        setDuration(video.duration);
      }
    };

    video.addEventListener("play", handlePlay);
    video.addEventListener("pause", handlePause);
    video.addEventListener("timeupdate", handleTimeUpdate);
    video.addEventListener("loadedmetadata", handleLoadedMetadata);
    video.addEventListener("durationchange", handleDurationChange);

    return () => {
      video.removeEventListener("play", handlePlay);
      video.removeEventListener("pause", handlePause);
      video.removeEventListener("timeupdate", handleTimeUpdate);
      video.removeEventListener("loadedmetadata", handleLoadedMetadata);
      video.removeEventListener("durationchange", handleDurationChange);
    };
  }, [isDragging]);

  // 字幕トラックの設定と切り替え処理
  useEffect(() => {
    const video = videoRef.current;
    if (!video) return;

    const updateSubtitles = () => {
      if (!video.textTracks) return;

      console.log("Updating subtitles. Selected:", selectedSubtitle);
      console.log("Available text tracks:", video.textTracks.length);

      // すべての字幕トラックを非表示にする
      for (let i = 0; i < video.textTracks.length; i++) {
        const track = video.textTracks[i];
        console.log(`Track ${i}: kind=${track.kind}, language=${track.language}, mode=${track.mode}, label=${track.label}`);
        if (track.kind === "subtitles") {
          track.mode = "hidden";
        }
      }

      // 選択された字幕トラックを表示する
      if (selectedSubtitle) {
        for (let i = 0; i < video.textTracks.length; i++) {
          const track = video.textTracks[i];
          if (track.kind === "subtitles" && track.language === selectedSubtitle) {
            console.log(`Activating subtitle track: ${track.language}`);
            track.mode = "showing";
            break;
          }
        }
      }
    };

    // ビデオのメタデータが読み込まれた後に字幕を設定
    const handleLoadedMetadata = () => {
      console.log("Video metadata loaded");
      updateSubtitles();
    };

    // 字幕トラックが読み込まれたとき
    const handleTrackLoad = () => {
      console.log("Subtitle track loaded");
      updateSubtitles();
    };

    // 字幕トラックの読み込みエラーを監視
    const handleTrackError = (event: Event) => {
      const track = event.target as HTMLTrackElement;
      console.error("Subtitle track error:", {
        src: track.src,
        srclang: track.srclang,
        readyState: track.readyState
      });
    };

    video.addEventListener("loadedmetadata", handleLoadedMetadata);
    
    // 各トラック要素にイベントハンドラーを追加
    const tracks = video.querySelectorAll("track");
    tracks.forEach((track) => {
      track.addEventListener("load", handleTrackLoad);
      track.addEventListener("error", handleTrackError);
    });

    // 初回設定（メタデータが既に読み込まれている場合）
    if (video.readyState >= 1) {
      updateSubtitles();
    }

    return () => {
      video.removeEventListener("loadedmetadata", handleLoadedMetadata);
      tracks.forEach((track) => {
        track.removeEventListener("load", handleTrackLoad);
        track.removeEventListener("error", handleTrackError);
      });
    };
  }, [selectedSubtitle, subtitles]);

  // デフォルトで最初の字幕を選択（オプション）
  useEffect(() => {
    if (subtitles.length > 0 && !selectedSubtitle) {
      // デフォルトでは字幕なし
      // 最初の字幕を自動選択したい場合は以下を有効化
      // setSelectedSubtitle(subtitles[0].lang);
    }
  }, [subtitles, selectedSubtitle]);

  // 再生/一時停止の切り替え
  const togglePlayPause = () => {
    const video = videoRef.current;
    if (!video) return;
    
    if (isPlaying) {
      video.pause();
    } else {
      video.play();
    }
  };

  // 巻き戻し（-10秒）
  const rewind = () => {
    const video = videoRef.current;
    if (!video) return;
    video.currentTime = Math.max(0, video.currentTime - 10);
  };

  // 早送り（+10秒）
  const fastForward = () => {
    const video = videoRef.current;
    if (!video) return;
    video.currentTime = Math.min(video.duration, video.currentTime + 10);
  };

  // シークバーのクリック/ドラッグ処理
  const handleSeek = useCallback((clientX: number) => {
    const bar = seekBarRef.current;
    if (!bar || duration === 0) return;
    
    const rect = bar.getBoundingClientRect();
    const clickX = clientX - rect.left;
    const ratio = Math.max(0, Math.min(1, clickX / rect.width));
    const newTime = duration * ratio;
    
    setCurrentTime(newTime);
    const video = videoRef.current;
    if (video) {
      video.currentTime = newTime;
    }
  }, [duration]);

  // シークバーのクリック
  const handleSeekClick = (e: React.MouseEvent<HTMLDivElement>) => {
    handleSeek(e.clientX);
  };

  // シークバーのドラッグ開始
  const handleSeekMouseDown = (e: React.MouseEvent<HTMLDivElement>) => {
    setIsDragging(true);
    handleSeek(e.clientX);
  };

  // ドラッグイベントのリスナー
  useEffect(() => {
    if (isDragging) {
      const handleMouseMove = (e: MouseEvent) => {
        handleSeek(e.clientX);
      };
      const handleMouseUp = () => {
        setIsDragging(false);
      };

      window.addEventListener("mousemove", handleMouseMove);
      window.addEventListener("mouseup", handleMouseUp);
      return () => {
        window.removeEventListener("mousemove", handleMouseMove);
        window.removeEventListener("mouseup", handleMouseUp);
      };
    }
  }, [isDragging, handleSeek]);

  // 時間をフォーマット（MM:SS）
  const formatTime = (time: number): string => {
    if (isNaN(time)) return "0:00";
    const minutes = Math.floor(time / 60);
    const seconds = Math.floor(time % 60);
    return `${minutes}:${seconds.toString().padStart(2, "0")}`;
  };

  // シークバーのパーセンテージ計算
  const seekPercentage = duration > 0 ? (currentTime / duration) * 100 : 0;

  return (
    <div className="video-player-container">
      <div className="video-wrapper">
        <video
          ref={videoRef}
          src={videoUrl}
          className="video-element"
          crossOrigin="anonymous"
        >
          {subtitles.map((sub) => (
            <track
              key={sub.lang}
              kind="subtitles"
              srcLang={sub.lang}
              src={sub.url}
              label={sub.label}
              default={false}
            />
          ))}
        </video>
        
        {/* カスタムコントロールバー */}
        <div className="video-controls">
          {/* シークバー */}
          <div
            ref={seekBarRef}
            className="custom-seekbar"
            onClick={handleSeekClick}
            onMouseDown={handleSeekMouseDown}
          >
            <div
              className="custom-seekbar-progress"
              style={{ width: `${seekPercentage}%` }}
            ></div>
            <div
              className="custom-seekbar-thumb"
              style={{ left: `${seekPercentage}%` }}
            ></div>
          </div>

          {/* コントロールボタン */}
          <div className="controls-row">
            <div className="controls-left">
              <button
                onClick={togglePlayPause}
                className="control-button play-pause-button"
                aria-label={isPlaying ? "一時停止" : "再生"}
              >
                {isPlaying ? (
                  <svg width="24" height="24" viewBox="0 0 24 24" fill="currentColor">
                    <path d="M6 4h4v16H6V4zm8 0h4v16h-4V4z" />
                  </svg>
                ) : (
                  <svg width="24" height="24" viewBox="0 0 24 24" fill="currentColor">
                    <path d="M8 5v14l11-7z" />
                  </svg>
                )}
              </button>
              
              <button
                onClick={rewind}
                className="control-button"
                aria-label="10秒巻き戻し"
              >
                <svg width="24" height="24" viewBox="0 0 24 24" fill="currentColor">
                  <path d="M11 18V6l-8.5 6 8.5 6zm.5-6l8.5 6V6l-8.5 6z" />
                  <text x="4" y="16" fontSize="10" fill="currentColor">10</text>
                </svg>
              </button>
              
              <button
                onClick={fastForward}
                className="control-button"
                aria-label="10秒早送り"
              >
                <svg width="24" height="24" viewBox="0 0 24 24" fill="currentColor">
                  <path d="M4 18l8.5-6L4 6v12zm9-12v12l8.5-6L13 6z" />
                  <text x="4" y="16" fontSize="10" fill="currentColor">10</text>
                </svg>
              </button>
            </div>

            {/* 時間表示 */}
            <div className="time-display">
              <span>{formatTime(currentTime)}</span>
              <span className="time-separator">/</span>
              <span>{formatTime(duration)}</span>
            </div>
          </div>
        </div>
      </div>
      
      {subtitles.length > 0 && (
        <div className="subtitle-controls">
          <label className="subtitle-label">
            字幕言語:
            <select
              value={selectedSubtitle}
              onChange={(e) => setSelectedSubtitle(e.target.value)}
              className="subtitle-select"
            >
              <option value="">字幕なし</option>
              {subtitles.map((sub) => (
                <option key={sub.lang} value={sub.lang}>
                  {sub.label}
                </option>
              ))}
            </select>
          </label>
        </div>
      )}
    </div>
  );
}

