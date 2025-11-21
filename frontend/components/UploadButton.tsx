"use client";

interface UploadButtonProps {
  onClick: () => void;
  disabled?: boolean;
  loading?: boolean;
}

export default function UploadButton({
  onClick,
  disabled = false,
  loading = false,
}: UploadButtonProps) {
  return (
    <button
      className="upload-button"
      onClick={onClick}
      disabled={disabled || loading}
    >
      {loading ? "処理中..." : "アップロードして翻訳開始"}
    </button>
  );
}

