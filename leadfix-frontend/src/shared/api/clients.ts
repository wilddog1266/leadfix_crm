import type { Client, ClientPage, ClientRequest } from "../types/client";
import { apiBlobRequest, apiRequest } from "./client";

type ListClientsParams = {
  search?: string;
  page?: number;
  size?: number;
  sort?: string;
  includeArchived?: boolean;
  archivedOnly?: boolean;
};

export const clientsApi = {
  get(id: number) {
    return apiRequest<Client>(`/clients/${id}`);
  },

  list(params: ListClientsParams = {}) {
    const query = buildClientsQuery(params);

    return apiRequest<ClientPage>(`/clients?${query.toString()}`);
  },

  exportCsv(params: ListClientsParams = {}) {
    const query = buildClientsQuery(params, false);
    return apiBlobRequest(`/clients/export?${query.toString()}`);
  },

  create(request: ClientRequest) {
    return apiRequest<Client>("/clients", {
      method: "POST",
      body: cleanClientRequest(request)
    });
  },

  update(id: number, request: ClientRequest) {
    return apiRequest<Client>(`/clients/${id}`, {
      method: "PUT",
      body: cleanClientRequest(request)
    });
  },

  archive(id: number) {
    return apiRequest<Client>(`/clients/${id}/archive`, { method: "POST" });
  },

  restore(id: number) {
    return apiRequest<Client>(`/clients/${id}/restore`, { method: "POST" });
  }
};

function buildClientsQuery(params: ListClientsParams, includePaging = true) {
  const query = new URLSearchParams();

  if (params.search) {
    query.set("search", params.search);
  }

  if (includePaging) {
    query.set("page", String(params.page ?? 0));
    query.set("size", String(params.size ?? 20));
  }
  query.set("sort", params.sort ?? "createdAt,desc");

  if (params.includeArchived) {
    query.set("includeArchived", "true");
  }
  if (params.archivedOnly) {
    query.set("archivedOnly", "true");
  }

  return query;
}

function cleanClientRequest(request: ClientRequest): ClientRequest {
  return {
    fullName: request.fullName.trim(),
    phone: request.phone.trim(),
    email: optionalTrim(request.email),
    source: optionalTrim(request.source),
    notes: optionalTrim(request.notes)
  };
}

function optionalTrim(value?: string) {
  const trimmed = value?.trim();
  return trimmed ? trimmed : undefined;
}
