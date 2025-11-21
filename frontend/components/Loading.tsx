"use client";

interface LoadingProps {
  message?: string;
}

export default function Loading({ message = "処理中..." }: LoadingProps) {
  return (
    <div className="loading-container">
      <div className="loading-spinner"></div>
      <p className="loading-message">{message}</p>
    </div>
  );
}

