"use client";

import { useState, useRef, useEffect } from "react";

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
  const [selectedSubtitle, setSelectedSubtitle] = useState<string>("");
  const [isPlaying, setIsPlaying] = useState(false);

  useEffect(() => {
    const video = videoRef.current;
    if (!video) return;

    const handlePlay = () => setIsPlaying(true);
    const handlePause = () => setIsPlaying(false);

    video.addEventListener("play", handlePlay);
    video.addEventListener("pause", handlePause);

    return () => {
      video.removeEventListener("play", handlePlay);
      video.removeEventListener("pause", handlePause);
    };
  }, []);

  // const togglePlay = () => {
  //   const video = videoRef.current;
  //   if (!video) return;

  //   if (isPlaying) {
  //     video.pause();
  //   } else {
  //     video.play();
  //   }
  // };

  return (
    <div className="video-player-container">
      <div className="video-wrapper">
        <video
          ref={videoRef}
          src={videoUrl}
          controls
          className="video-element"
        >
          {subtitles.map((sub) => (
            <track
              key={sub.lang}
              kind="subtitles"
              srcLang={sub.lang}
              src={sub.url}
              label={sub.label}
              default={selectedSubtitle === sub.lang}
            />
          ))}
        </video>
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

