import { apiRequest } from "./client";

export type TelegramPublicConfig = {
  miniAppUrl: string | null;
};

export const telegramConfigApi = {
  getPublicConfig() {
    return apiRequest<TelegramPublicConfig>("/public/telegram/config", {
      auth: false
    });
  }
};
