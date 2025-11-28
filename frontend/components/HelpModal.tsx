"use client";

import { useState } from "react";
import "@/components/HelpModal.css";

export default function HelpModal() {
  const [isOpen, setIsOpen] = useState(false);

  return (
    <>
      <button
        className="help-button"
        onClick={() => setIsOpen(true)}
        aria-label="ヘルプを表示"
        title="ヘルプ"
      >
        <svg
          width="24"
          height="24"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          strokeWidth="2"
          strokeLinecap="round"
          strokeLinejoin="round"
        >
          <circle cx="12" cy="12" r="10"></circle>
          <path d="M9.09 9a3 3 0 0 1 5.83 1c0 2-3 3-3 3"></path>
          <line x1="12" y1="17" x2="12.01" y2="17"></line>
        </svg>
      </button>

      {isOpen && (
        <div className="help-modal-overlay" onClick={() => setIsOpen(false)}>
          <div className="help-modal-content" onClick={(e) => e.stopPropagation()}>
            <div className="help-modal-header">
              <h2>アプリの使い方</h2>
              <button
                className="help-modal-close"
                onClick={() => setIsOpen(false)}
                aria-label="閉じる"
              >
                <svg
                  width="24"
                  height="24"
                  viewBox="0 0 24 24"
                  fill="none"
                  stroke="currentColor"
                  strokeWidth="2"
                  strokeLinecap="round"
                  strokeLinejoin="round"
                >
                  <line x1="18" y1="6" x2="6" y2="18"></line>
                  <line x1="6" y1="6" x2="18" y2="18"></line>
                </svg>
              </button>
            </div>

            <div className="help-modal-body">
              <section>
                <h3>📹 アプリについて</h3>
                <p>
                  このアプリは、動画に自動で字幕を生成し、複数の言語に翻訳できるツールです。
                  音声を自動で文字起こしし、選択した言語に翻訳して字幕ファイル（SRT形式）を生成します。
                </p>
              </section>

              <section>
                <h3>📤 ファイルのアップロード</h3>
                <ul>
                  <li>
                    <strong>対応形式:</strong> MP4, MOV, AVI, WebM, MKV など
                  </li>
                  <li>
                    <strong>ファイルサイズ上限:</strong> 500MB
                  </li>
                  <li>
                    <strong>推奨サイズ:</strong> 100MB以下（処理が速くなります）
                  </li>
                  <li>
                    <strong>自動圧縮:</strong> 10MB以上のファイルは自動で圧縮されます
                  </li>
                </ul>
              </section>

              <section>
                <h3>🌐 翻訳言語の選択</h3>
                <p>
                  字幕を生成したい言語を1つ以上選択してください。
                </p>
                <p>
                  <strong>対応言語:</strong> 日本語、英語、フランス語、スペイン語、ドイツ語...その他については随時追加予定です。
                </p>
              </section>

              <section>
                <h3>⚙️ 処理の流れ</h3>
                <ol>
                  <li>動画ファイルをアップロード</li>
                  <li>音声を抽出</li>
                  <li>音声を文字起こし</li>
                  <li>選択した言語に翻訳</li>
                  <li>字幕ファイルを生成</li>
                </ol>
                <p className="help-note">
                  ⏱️ 処理時間は動画の長さやサイズによって異なります（通常1-5分程度）
                </p>
              </section>

              <section>
                <h3>💡 ヒント</h3>
                <ul>
                  <li>音声がクリアな動画ほど、文字起こしの精度が向上します</li>
                  <li>大きなファイルは処理に時間がかかります</li>
                  <li>処理完了後、動画プレーヤーで字幕を確認できます</li>
                  <li>字幕が埋め込まれた動画をダウンロードすることもできます</li>
                </ul>
              </section>

              <section>
                <h3>⚠️ 注意事項</h3>
                <ul>
                  <li>動画ファイルは一時的に保存されますが永続的ではないため処理後消去されます。</li>
                  <li>APIレート制限により、処理が遅延する場合があります</li>
                  <li>同時に処理できる動画数に制限があります</li>
                </ul>
              </section>
            </div>

            <div className="help-modal-footer">
              <button
                className="help-modal-ok-button"
                onClick={() => setIsOpen(false)}
              >
                閉じる
              </button>
            </div>
          </div>
        </div>
      )}
    </>
  );
}

