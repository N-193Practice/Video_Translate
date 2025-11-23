import { FFmpeg } from "@ffmpeg/ffmpeg";
import { fetchFile } from "@ffmpeg/util";

let ffmpegInstance: FFmpeg | null = null;
let isLoaded = false;

/**
 * FFmpegインスタンスを取得（シングルトン）
 */
export async function getFFmpeg(): Promise<FFmpeg> {
  if (ffmpegInstance && isLoaded) {
    return ffmpegInstance;
  }

  const ffmpeg = new FFmpeg();
  ffmpegInstance = ffmpeg;

  // ログ出力（デバッグ用）
  ffmpeg.on("log", ({ message }) => {
    console.log("[FFmpeg]", message);
  });

  // 進捗情報
  ffmpeg.on("progress", ({ progress, time }) => {
    if (time !== undefined) {
      console.log(`[FFmpeg] Progress: ${(progress * 100).toFixed(2)}% (${time}ms)`);
    }
  });

  try {
    // FFmpegのWASMファイルをロード
    // publicフォルダに配置したファイルをfetchで取得してBlob URLに変換
    // これによりNext.jsの動的import制限を回避
    console.log("[FFmpeg] 初期化開始...");
    
    // ファイルをfetchで取得
    const [coreResponse, wasmResponse] = await Promise.all([
      fetch("/ffmpeg/ffmpeg-core.js"),
      fetch("/ffmpeg/ffmpeg-core.wasm"),
    ]);
    
    if (!coreResponse.ok || !wasmResponse.ok) {
      throw new Error(`FFmpegコアファイルの取得に失敗しました: core=${coreResponse.status}, wasm=${wasmResponse.status}`);
    }
    
    // Blobに変換してBlob URLを作成
    const [coreBlob, wasmBlob] = await Promise.all([
      coreResponse.blob(),
      wasmResponse.blob(),
    ]);
    
    const coreBlobURL = URL.createObjectURL(coreBlob);
    const wasmBlobURL = URL.createObjectURL(wasmBlob);
    
    try {
      await ffmpeg.load({
        coreURL: coreBlobURL,
        wasmURL: wasmBlobURL,
      });
    } finally {
      // Blob URLをクリーンアップ（メモリリーク防止）
      // 注意: load完了後もFFmpegが使用する可能性があるため、すぐに削除しない
      // アプリケーション終了時に削除される
    }

    isLoaded = true;
    console.log("[FFmpeg] 初期化完了");
    return ffmpeg;
  } catch (error) {
    console.error("[FFmpeg] 初期化エラー:", error);
    const errorMessage = error instanceof Error ? error.message : String(error);
    throw new Error(`FFmpegの初期化に失敗しました: ${errorMessage}`);
  }
}

/**
 * 動画ファイルを圧縮
 * @param file 元の動画ファイル
 * @param options 圧縮オプション
 * @returns 圧縮された動画ファイル（Blob）
 */
export async function compressVideo(
  file: File,
  options: {
    maxWidth?: number;
    maxHeight?: number;
    bitrate?: string;
    quality?: number; // 0-51 (低いほど高品質、23が推奨)
    onProgress?: (progress: number) => void;
  } = {}
): Promise<Blob> {
  const {
    maxWidth = 1280,
    maxHeight = 720,
    bitrate = "2M",
    quality = 23,
    onProgress,
  } = options;

  const ffmpeg = await getFFmpeg();
  
  const inputFileName = "input." + file.name.split(".").pop();
  const outputFileName = "output.mp4";

  try {
    // 入力ファイルをFFmpegに読み込む
    console.log("[FFmpeg] ファイルを読み込み中...");
    await ffmpeg.writeFile(inputFileName, await fetchFile(file));

    // 進捗コールバックを設定
    if (onProgress) {
      ffmpeg.on("progress", ({ progress: p }) => {
        onProgress(p);
      });
    }

    // 動画を圧縮
    // -fflags +genpts: PTS（Presentation Timestamp）を再生成してdurationを安定化
    // -vsync 2: フレーム間隔を揃えてブラウザのduration取得を安定化
    // -vf scale: 解像度をリサイズ（アスペクト比を維持）
    // -b:v: ビデオビットレート
    // -crf: 品質（Constant Rate Factor、23が推奨）
    // -preset: エンコード速度（fast, medium, slowなど）
    // -movflags +faststart: Web再生最適化
    console.log("[FFmpeg] 動画を圧縮中...");
    await ffmpeg.exec([
      "-fflags", "+genpts", // PTS再生成でdurationを安定化
      "-vsync", "2", // フレーム同期でduration取得を安定化
      "-i", inputFileName,
      "-vf", `scale='min(${maxWidth},iw)':'min(${maxHeight},ih)':force_original_aspect_ratio=decrease`,
      "-c:v", "libx264",
      "-b:v", bitrate,
      "-crf", quality.toString(),
      "-preset", "medium",
      "-c:a", "aac",
      "-b:a", "128k",
      "-movflags", "+faststart",
      "-y", // 上書き確認なし
      outputFileName,
    ]);

    // 出力ファイルを取得
    const data = await ffmpeg.readFile(outputFileName);
    // FileData (Uint8Array | string) をBlobに変換
    let blob: Blob;
    if (data instanceof Uint8Array) {
      // Uint8Arrayを直接Blobに変換（型アサーションを使用）
      blob = new Blob([data as unknown as BlobPart], { type: "video/mp4" });
    } else {
      // 文字列の場合はBlobに変換
      blob = new Blob([data], { type: "video/mp4" });
    }

    // 一時ファイルを削除
    await ffmpeg.deleteFile(inputFileName);
    await ffmpeg.deleteFile(outputFileName);

    console.log(`[FFmpeg] 圧縮完了: ${(file.size / 1024 / 1024).toFixed(2)}MB -> ${(blob.size / 1024 / 1024).toFixed(2)}MB`);
    
    return blob;
  } catch (error) {
    console.error("[FFmpeg] 圧縮エラー:", error);
    throw new Error("動画の圧縮に失敗しました: " + (error instanceof Error ? error.message : String(error)));
  }
}

/**
 * 動画ファイルを圧縮してFileオブジェクトに変換
 */
export async function compressVideoToFile(
  file: File,
  options?: {
    maxWidth?: number;
    maxHeight?: number;
    bitrate?: string;
    quality?: number;
    onProgress?: (progress: number) => void;
  }
): Promise<File> {
  const blob = await compressVideo(file, options);
  return new File([blob], file.name, { type: "video/mp4" });
}

