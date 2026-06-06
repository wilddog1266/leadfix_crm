import type { ClientPage } from "../types/client";
import type { LeadPage } from "../types/lead";
import type { TeamUser, TelegramInviteResponse, UserCreateRequest, UserUpdateRequest } from "../types/user";
import type { UserRole } from "../types/auth";
import { apiRequest } from "./client";

export const usersApi = {
  list() {
    return apiRequest<TeamUser[]>("/users");
  },

  create(request: UserCreateRequest) {
    return apiRequest<TeamUser>("/users", {
      method: "POST",
      body: cleanCreateRequest(request)
    });
  },

  update(id: number, request: UserUpdateRequest) {
    return apiRequest<TeamUser>(`/users/${id}`, {
      method: "PUT",
      body: cleanUpdateRequest(request)
    });
  },

  updateEnabled(id: number, enabled: boolean) {
    return apiRequest<TeamUser>(`/users/${id}/enabled`, {
      method: "PATCH",
      body: { enabled }
    });
  },

  updateRole(id: number, role: Exclude<UserRole, "OWNER">) {
    return apiRequest<TeamUser>(`/users/${id}/role`, {
      method: "PATCH",
      body: { role }
    });
  },

  generateTelegramInvite(id: number) {
    return apiRequest<TelegramInviteResponse>(`/users/${id}/telegram-invite`, {
      method: "POST"
    });
  },

  regenerateTelegramInvite(id: number) {
    return apiRequest<TelegramInviteResponse>(`/users/${id}/telegram-invite/regenerate`, {
      method: "POST"
    });
  },

  accessibleClients(id: number, params: SelectorParams = {}) {
    const query = buildSelectorQuery(params);
    return apiRequest<ClientPage>(`/users/${id}/accessible-clients?${query.toString()}`);
  },

  accessibleLeads(id: number, params: SelectorParams & { clientId?: number } = {}) {
    const query = buildSelectorQuery(params);
    if (params.clientId) {
      query.set("clientId", String(params.clientId));
    }
    return apiRequest<LeadPage>(`/users/${id}/accessible-leads?${query.toString()}`);
  }
};

type SelectorParams = {
  search?: string;
  page?: number;
  size?: number;
};

function buildSelectorQuery(params: SelectorParams) {
  const query = new URLSearchParams();
  if (params.search) {
    query.set("search", params.search);
  }
  query.set("page", String(params.page ?? 0));
  query.set("size", String(params.size ?? 10));
  return query;
}

function cleanCreateRequest(request: UserCreateRequest): UserCreateRequest {
  return {
    fullName: request.fullName.trim(),
    email: request.email.trim().toLowerCase(),
    password: request.password,
    role: request.role,
    telegramUsername: cleanTelegramUsername(request.telegramUsername)
  };
}

function cleanUpdateRequest(request: UserUpdateRequest): UserUpdateRequest {
  return {
    fullName: request.fullName.trim(),
    email: request.email.trim().toLowerCase(),
    telegramUsername: cleanTelegramUsername(request.telegramUsername)
  };
}

function cleanTelegramUsername(value?: string) {
  const cleaned = value?.trim().replace(/^@/, "");
  return cleaned || undefined;
}
