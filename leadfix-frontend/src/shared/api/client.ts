import type { ApiErrorPayload, ApiFieldError, ApiResponse } from "../types/api";
import { getAccessToken } from "./tokenStorage";

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL ?? "http://localhost:8080/api";

type RequestOptions = Omit<RequestInit, "body"> & {
  body?: unknown;
  auth?: boolean;
  skipUnauthorizedHandlerForCodes?: string[];
};

let unauthorizedHandler: (() => void) | null = null;

export class ApiError extends Error {
  status: number;
  code?: string;
  details?: ApiFieldError[];

  constructor(status: number, message: string, code?: string, details?: ApiFieldError[]) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.code = code;
    this.details = details;
  }
}

export function setUnauthorizedHandler(handler: (() => void) | null): void {
  unauthorizedHandler = handler;
}

export async function apiRequest<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const headers = new Headers(options.headers);

  if (options.body !== undefined) {
    headers.set("Content-Type", "application/json");
  }

  if (options.auth !== false) {
    const token = getAccessToken();
    if (token) {
      headers.set("Authorization", `Bearer ${token}`);
    }
  }

  const response = await fetch(`${API_BASE_URL}${path}`, {
    ...options,
    credentials: options.credentials ?? "include",
    headers,
    body: options.body === undefined ? undefined : JSON.stringify(options.body)
  });

  const payload = await readJson<ApiResponse<T> | ApiErrorPayload>(response);

  if (!response.ok) {
    const errorPayload = payload as ApiErrorPayload | null;
    if (response.status === 401 && !shouldSkipUnauthorizedHandler(errorPayload?.code, options.skipUnauthorizedHandlerForCodes)) {
      unauthorizedHandler?.();
    }

    throw new ApiError(
      response.status,
      errorPayload?.message ?? "Request failed",
      errorPayload?.code,
      errorPayload?.errors
    );
  }

  const apiPayload = payload as ApiResponse<T>;
  return apiPayload.data;
}

export async function apiFormRequest<T>(path: string, formData: FormData, options: Omit<RequestOptions, "body"> = {}): Promise<T> {
  const headers = authHeaders(options);

  const response = await fetch(`${API_BASE_URL}${path}`, {
    ...options,
    method: options.method ?? "POST",
    credentials: options.credentials ?? "include",
    headers,
    body: formData
  });

  const payload = await readJson<ApiResponse<T> | ApiErrorPayload>(response);

  if (!response.ok) {
    handleError(response, payload);
  }

  return (payload as ApiResponse<T>).data;
}

export async function apiBlobRequest(path: string, options: Omit<RequestOptions, "body"> = {}): Promise<Blob> {
  const headers = authHeaders(options);

  const response = await fetch(`${API_BASE_URL}${path}`, {
    ...options,
    credentials: options.credentials ?? "include",
    headers
  });

  if (!response.ok) {
    const payload = await readJson<ApiErrorPayload>(response);
    handleError(response, payload);
  }

  return response.blob();
}

function authHeaders(options: Omit<RequestOptions, "body">) {
  const headers = new Headers(options.headers);
  if (options.auth !== false) {
    const token = getAccessToken();
    if (token) {
      headers.set("Authorization", `Bearer ${token}`);
    }
  }
  return headers;
}

function handleError(response: Response, payload: ApiErrorPayload | ApiResponse<unknown> | null): never {
  if (response.status === 401) {
    unauthorizedHandler?.();
  }

  const errorPayload = payload as ApiErrorPayload | null;
  throw new ApiError(
    response.status,
    errorPayload?.message ?? "Request failed",
    errorPayload?.code,
    errorPayload?.errors
  );
}

function shouldSkipUnauthorizedHandler(code?: string, skippedCodes: string[] = []) {
  return Boolean(code && skippedCodes.includes(code));
}

async function readJson<T>(response: Response): Promise<T | null> {
  const text = await response.text();
  if (!text) {
    return null;
  }

  try {
    return JSON.parse(text) as T;
  } catch {
    throw new ApiError(response.status, "The server returned an invalid response.");
  }
}
