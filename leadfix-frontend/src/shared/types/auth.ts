export type UserRole = "OWNER" | "MANAGER" | "TECHNICIAN";

export type CurrentUser = {
  id: number;
  companyId: number;
  companyName: string;
  email: string;
  fullName: string;
  role: UserRole;
  enabled: boolean;
  createdAt: string;
  telegramLinked: boolean;
  telegramUsername?: string | null;
  telegramFirstName?: string | null;
  telegramLastName?: string | null;
  telegramLinkedAt?: string | null;
};

export type AuthResponse = {
  accessToken: string;
  tokenType: string;
  expiresInSeconds: number;
  user: CurrentUser;
};

export type LoginRequest = {
  email: string;
  password: string;
};

export type RegisterRequest = {
  companyName: string;
  fullName: string;
  email: string;
  password: string;
};

export type TelegramWidgetAuthPayload = {
  id: number;
  first_name?: string;
  last_name?: string;
  username?: string;
  photo_url?: string;
  auth_date: number;
  hash: string;
};
