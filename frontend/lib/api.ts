/**
 * API URLを取得するユーティリティ
 * 環境変数 NEXT_PUBLIC_API_URL が設定されている場合はそれを使用
 * 未設定の場合は localhost:8080 を使用（開発環境用）
 */
export const getApiUrl = (): string => {
  const apiUrl = process.env.NEXT_PUBLIC_API_URL || "http://localhost:8080";
  
  // デバッグ用：本番環境で使用されているURLを確認
  if (typeof window !== "undefined" && process.env.NODE_ENV === "production") {
    console.log("[API] Using backend URL:", apiUrl);
  }
  
  return apiUrl;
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

