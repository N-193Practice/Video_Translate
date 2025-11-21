"use client";

interface VideoUploadProps {
  onFileSelect: (file: File | null) => void;
  selectedFile: File | null;
}

export default function VideoUpload({ onFileSelect, selectedFile }: VideoUploadProps) {
  const handleFileChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0] || null;
    onFileSelect(file);
  };

  return (
    <div className="video-upload">
      <label className="upload-label">
        <input
          type="file"
          accept="video/*"
          onChange={handleFileChange}
          className="file-input"
        />
        <div className="upload-area">
          {selectedFile ? (
            <div className="file-selected">
              <span className="file-name">{selectedFile.name}</span>
              <span className="file-size">
                ({(selectedFile.size / 1024 / 1024).toFixed(2)} MB)
              </span>
            </div>
          ) : (
            <div className="upload-placeholder">
              <span>動画ファイルを選択してください</span>
            </div>
          )}
        </div>
      </label>
    </div>
  );
}

