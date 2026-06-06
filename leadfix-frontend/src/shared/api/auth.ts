import type { AuthResponse, CurrentUser, LoginRequest, RegisterRequest, TelegramWidgetAuthPayload } from "../types/auth";
import { apiRequest } from "./client";

type AccessTokenResponse = {
  accessToken: string;
  tokenType: string;
  expiresInSeconds: number;
};

export const authApi = {
  register(request: RegisterRequest) {
    return apiRequest<AuthResponse>("/auth/register", {
      method: "POST",
      body: request,
      auth: false
    });
  },

  login(request: LoginRequest) {
    return apiRequest<AuthResponse>("/auth/login", {
      method: "POST",
      body: request,
      auth: false
    });
  },

  loginWithTelegram(initData: string) {
    return apiRequest<AuthResponse>("/auth/telegram", {
      method: "POST",
      body: { initData },
      auth: false
    });
  },

  loginWithTelegramWidget(payload: TelegramWidgetAuthPayload) {
    return apiRequest<AuthResponse>("/auth/telegram/widget", {
      method: "POST",
      body: payload,
      auth: false
    });
  },

  linkTelegram(initData: string) {
    return apiRequest<CurrentUser>("/auth/telegram/link", {
      method: "POST",
      body: { initData },
      skipUnauthorizedHandlerForCodes: ["INVALID_TELEGRAM_AUTH"]
    });
  },

  linkTelegramInvite(initData: string, inviteToken: string) {
    return apiRequest<CurrentUser>("/auth/telegram/link-invite", {
      method: "POST",
      body: { initData, inviteToken },
      skipUnauthorizedHandlerForCodes: ["INVALID_TELEGRAM_AUTH"]
    });
  },

  unlinkTelegram() {
    return apiRequest<CurrentUser>("/auth/telegram/unlink", {
      method: "POST"
    });
  },

  refresh() {
    return apiRequest<AccessTokenResponse>("/auth/refresh", {
      method: "POST",
      auth: false
    });
  },

  logout() {
    return apiRequest<void>("/auth/logout", {
      method: "POST",
      auth: false
    });
  },

  me() {
    return apiRequest<CurrentUser>("/auth/me");
  }
};
