/**
 * API URLを取得するユーティリティ
 * 環境変数 NEXT_PUBLIC_API_URL が設定されている場合はそれを使用
 * 未設定の場合は localhost:8080 を使用（開発環境用）
 */
export const getApiUrl = (): string => {
  if (typeof window !== "undefined") {
    // クライアントサイド
    return process.env.NEXT_PUBLIC_API_URL || "http://localhost:8080";
  }
  // サーバーサイド
  return process.env.NEXT_PUBLIC_API_URL || "http://localhost:8080";
};

/**
 * APIエンドポイントの完全なURLを生成
 */
export const apiUrl = (endpoint: string): string => {
  const baseUrl = getApiUrl();
  // エンドポイントが既に完全なURLの場合はそのまま返す
  if (endpoint.startsWith("http://") || endpoint.startsWith("https://")) {
    return endpoint;
  }
  // エンドポイントが / で始まる場合は結合
  const cleanEndpoint = endpoint.startsWith("/") ? endpoint : `/${endpoint}`;
  return `${baseUrl}${cleanEndpoint}`;
};

