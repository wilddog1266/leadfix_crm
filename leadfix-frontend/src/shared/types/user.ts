import type { UserRole } from "./auth";

export type TeamUser = {
  id: number;
  fullName: string;
  email: string;
  role: UserRole;
  enabled: boolean;
  telegramLinked: boolean;
  telegramUsername?: string | null;
  telegramFirstName?: string | null;
  telegramLastName?: string | null;
  telegramLinkedAt?: string | null;
  telegramInvitePending: boolean;
  telegramInviteLink?: string | null;
  telegramInviteCreatedAt?: string | null;
  telegramInviteExpiresAt?: string | null;
  createdAt: string;
  updatedAt: string;
};

export type Assignee = {
  id: number;
  fullName: string;
  email: string;
  role: UserRole;
  telegramLinked: boolean;
};

export type UserCreateRequest = {
  fullName: string;
  email: string;
  password: string;
  role: Exclude<UserRole, "OWNER">;
  telegramUsername?: string;
};

export type UserUpdateRequest = {
  fullName: string;
  email: string;
  telegramUsername?: string;
};

export type TelegramInviteResponse = {
  userId: number;
  inviteLink: string;
  inviteCreatedAt?: string | null;
  inviteExpiresAt?: string | null;
};
