export const API_BASE_URL: string =
  import.meta.env.VITE_API_URL || "http://localhost:8080";

export type UserRole = "CUSTOMER" | "EMPLOYEE" | "DELIVERY_DRIVER" | "MANAGER";

export interface AuthSession {
  token: string;
  userId: string;
  role: UserRole;
  name?: string;
  loyaltyPoints?: number;
}

export interface ApiErrorPayload {
  error?: string;
  message?: string;
  status?: number;
  timestamp?: string;
}

export class ApiError extends Error {
  public readonly status: number;
  public readonly errorCode: string;

  constructor(message: string, status: number, errorCode = "ApiError") {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.errorCode = errorCode;
  }
}

const AUTH_STORAGE_KEY = "restaurant.auth";

/**
 * Uses sessionStorage (isolated per browser tab) so opening /app, /kitchen, /pos,
 * /driver, and /admin simultaneously in different tabs never overwrites another role's token.
 */
export function getAuth(): AuthSession | null {
  try {
    const raw = sessionStorage.getItem(AUTH_STORAGE_KEY);
    if (!raw) {
      return null;
    }
    return JSON.parse(raw) as AuthSession;
  } catch {
    return null;
  }
}

export function setAuth(session: AuthSession): void {
  sessionStorage.setItem(AUTH_STORAGE_KEY, JSON.stringify(session));
}

export function clearAuth(): void {
  sessionStorage.removeItem(AUTH_STORAGE_KEY);
}

export interface ApiRequestOptions extends Omit<RequestInit, "body"> {
  body?: unknown;
  skipAuth?: boolean;
}

function normalizeBearerHeader(token: string): string {
  const trimmed = token.trim();
  return trimmed.startsWith("Bearer ") ? trimmed : `Bearer ${trimmed}`;
}

export async function apiRequest<T>(
  path: string,
  options: ApiRequestOptions = {}
): Promise<T> {
  const { body, headers: customHeaders, skipAuth = false, ...rest } = options;
  const headers = new Headers(customHeaders);

  if (body !== undefined && !headers.has("Content-Type")) {
    headers.set("Content-Type", "application/json");
  }

  if (!skipAuth && !headers.has("Authorization")) {
    const auth = getAuth();
    if (auth?.token) {
      headers.set("Authorization", normalizeBearerHeader(auth.token));
    }
  }

  const normalizedPath = path.startsWith("/") ? path : `/${path}`;
  const response = await fetch(`${API_BASE_URL}${normalizedPath}`, {
    ...rest,
    headers,
    body: body !== undefined ? JSON.stringify(body) : undefined,
  });

  if (!response.ok) {
    let errorMessage = `HTTP error ${response.status}`;
    let errorCode = "HttpError";

    try {
      const payload = (await response.json()) as ApiErrorPayload;
      if (payload?.message) {
        errorMessage = payload.message;
      }
      if (payload?.error) {
        errorCode = payload.error;
      }
    } catch {
      // Response body is not JSON; keep fallback status message.
    }

    throw new ApiError(errorMessage, response.status, errorCode);
  }

  if (response.status === 204) {
    return undefined as T;
  }

  const text = await response.text();
  if (!text) {
    return undefined as T;
  }

  return JSON.parse(text) as T;
}

export const api = {
  get: <T>(path: string, options?: ApiRequestOptions) =>
    apiRequest<T>(path, { ...options, method: "GET" }),
  post: <T>(path: string, body?: unknown, options?: ApiRequestOptions) =>
    apiRequest<T>(path, { ...options, method: "POST", body }),
  put: <T>(path: string, body?: unknown, options?: ApiRequestOptions) =>
    apiRequest<T>(path, { ...options, method: "PUT", body }),
  patch: <T>(path: string, body?: unknown, options?: ApiRequestOptions) =>
    apiRequest<T>(path, { ...options, method: "PATCH", body }),
  delete: <T>(path: string, options?: ApiRequestOptions) =>
    apiRequest<T>(path, { ...options, method: "DELETE" }),
};
