import type { AccessTokenResponse, ApiErrorBody } from "./types";
const BASE_URL = (import.meta.env.VITE_API_BASE_URL ?? "").replace(/\/$/, "");
let accessToken: string | null = null;
let inFlightRefresh: Promise<string | null> | null = null;
let onSessionExpired: (() => void) | null = null;
export class ApiError extends Error {
  status: number;
  referenceId?: string;
  constructor(body: ApiErrorBody) {
    super(body.message || "Request failed");
    this.status = body.status;
    this.referenceId = body.referenceId;
  }
}
export function setAccessToken(token: string | null): void { accessToken = token; }
export function getAccessToken(): string | null { return accessToken; }
export function setSessionExpiredHandler(fn: (() => void) | null): void { onSessionExpired = fn; }
function readCookie(name: string): string | null {
  const prefix = name + "=";
  const match = document.cookie.split("; ").find((row) => row.startsWith(prefix));
  return match ? decodeURIComponent(match.slice(prefix.length)) : null;
}
export async function ensureCsrfToken(): Promise<string> {
  let token = readCookie("XSRF-TOKEN");
  if (!token) {
    await fetch(BASE_URL + "/api/v1/auth/csrf", { method: "GET", credentials: "include" });
    token = readCookie("XSRF-TOKEN");
  }
  return token ?? "";
}
export async function refreshAccessToken(): Promise<string | null> {
  if (inFlightRefresh) return inFlightRefresh;
  inFlightRefresh = (async () => {
    try {
      const xsrf = await ensureCsrfToken();
      const res = await fetch(BASE_URL + "/api/v1/auth/refresh", {
        method: "POST", credentials: "include", headers: { "X-XSRF-TOKEN": xsrf },
      });
      if (!res.ok) { accessToken = null; return null; }
      const data = (await res.json()) as AccessTokenResponse;
      accessToken = data.accessToken;
      return accessToken;
    } catch { accessToken = null; return null; } finally { inFlightRefresh = null; }
  })();
  return inFlightRefresh;
}
async function parseError(res: Response): Promise<ApiError> {
  try {
    const body = (await res.json()) as ApiErrorBody;
    return new ApiError({ status: body.status ?? res.status, message: body.message ?? ("Request failed (" + res.status + ")"), referenceId: body.referenceId });
  } catch { return new ApiError({ status: res.status, message: "Request failed (" + res.status + ")" }); }
}
export async function apiFetch<T>(path: string, options: RequestInit = {}, retryOn401 = true): Promise<T> {
  const headers = new Headers(options.headers);
  if (accessToken) headers.set("Authorization", "Bearer " + accessToken);
  if (options.body && !headers.has("Content-Type")) headers.set("Content-Type", "application/json");
  const res = await fetch(BASE_URL + path, { ...options, headers, credentials: "include" });
  if (res.status === 401 && retryOn401 && !path.startsWith("/api/v1/auth/")) {
    const refreshed = await refreshAccessToken();
    if (refreshed) return apiFetch<T>(path, options, false);
    if (onSessionExpired) onSessionExpired();
  }
  if (!res.ok) throw await parseError(res);
  if (res.status === 204) return undefined as T;
  return (await res.json()) as T;
}
export async function apiDownloadBlob(path: string): Promise<Blob> {
  const headers = new Headers();
  if (accessToken) headers.set("Authorization", "Bearer " + accessToken);
  let res = await fetch(BASE_URL + path, { method: "GET", headers, credentials: "include" });
  if (res.status === 401) {
    const refreshed = await refreshAccessToken();
    if (refreshed) {
      headers.set("Authorization", "Bearer " + refreshed);
      res = await fetch(BASE_URL + path, { method: "GET", headers, credentials: "include" });
    } else if (onSessionExpired) onSessionExpired();
  }
  if (!res.ok) throw await parseError(res);
  return res.blob();
}
export function buildQuery(params: Record<string, string | number | boolean | undefined | null>): string {
  const sp = new URLSearchParams();
  for (const [k, v] of Object.entries(params)) {
    if (v !== undefined && v !== null && v !== "") sp.set(k, String(v));
  }
  const s = sp.toString();
  return s ? "?" + s : "";
}
