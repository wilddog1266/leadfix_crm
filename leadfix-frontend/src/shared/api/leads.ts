import type { Lead, LeadPage, LeadPublicLink, LeadRequest, LeadStatus, PublicRepairStatus, RepairEvent, RepairEventRequest, RepairEventUpdateRequest } from "../types/lead";
import { apiBlobRequest, apiRequest } from "./client";

type ListLeadsParams = {
  search?: string;
  status?: LeadStatus | "";
  clientId?: number;
  source?: string;
  page?: number;
  size?: number;
  sort?: string;
};

export const leadsApi = {
  get(id: number) {
    return apiRequest<Lead>(`/leads/${id}`);
  },

  getPublicLink(id: number) {
    return apiRequest<LeadPublicLink>(`/leads/${id}/public-link`);
  },

  getPublicRepairStatus(token: string) {
    return apiRequest<PublicRepairStatus>(`/public/repair-status/${encodeURIComponent(token)}`, {
      auth: false
    });
  },

  list(params: ListLeadsParams = {}) {
    const query = buildLeadsQuery(params);

    return apiRequest<LeadPage>(`/leads?${query.toString()}`);
  },

  exportCsv(params: ListLeadsParams = {}) {
    const query = buildLeadsQuery(params, false);
    return apiBlobRequest(`/leads/export?${query.toString()}`);
  },

  create(request: LeadRequest) {
    return apiRequest<Lead>("/leads", {
      method: "POST",
      body: cleanLeadRequest(request)
    });
  },

  update(id: number, request: LeadRequest) {
    return apiRequest<Lead>(`/leads/${id}`, {
      method: "PUT",
      body: cleanLeadRequest(request)
    });
  },

  updateStatus(id: number, status: LeadStatus) {
    return apiRequest<Lead>(`/leads/${id}/status`, {
      method: "PATCH",
      body: { status }
    });
  },

  delete(id: number) {
    return apiRequest<void>(`/leads/${id}`, {
      method: "DELETE"
    });
  },

  listTimeline(leadId: number) {
    return apiRequest<RepairEvent[]>(`/leads/${leadId}/timeline`);
  },

  createTimelineEvent(leadId: number, request: RepairEventRequest) {
    return apiRequest<RepairEvent>(`/leads/${leadId}/timeline`, {
      method: "POST",
      body: request
    });
  },

  updateTimelineEvent(leadId: number, eventId: number, request: RepairEventUpdateRequest) {
    return apiRequest<RepairEvent>(`/leads/${leadId}/timeline/${eventId}`, {
      method: "PUT",
      body: request
    });
  },

  deleteTimelineEvent(leadId: number, eventId: number) {
    return apiRequest<void>(`/leads/${leadId}/timeline/${eventId}`, {
      method: "DELETE"
    });
  }
};

function buildLeadsQuery(params: ListLeadsParams, includePaging = true) {
  const query = new URLSearchParams();

  if (params.search) {
    query.set("search", params.search);
  }

  if (params.status) {
    query.set("status", params.status);
  }

  if (params.clientId) {
    query.set("clientId", String(params.clientId));
  }

  if (params.source) {
    query.set("source", params.source);
  }

  if (includePaging) {
    query.set("page", String(params.page ?? 0));
    query.set("size", String(params.size ?? 20));
  }
  query.set("sort", params.sort ?? "createdAt,desc");

  return query;
}

function cleanLeadRequest(request: LeadRequest): LeadRequest {
  return {
    clientId: request.clientId,
    deviceId: request.deviceId,
    assignedToUserId: request.assignedToUserId,
    assigneeIds: request.assigneeIds,
    customerName: request.customerName.trim(),
    customerPhone: request.customerPhone.trim(),
    deviceType: request.deviceType.trim(),
    deviceModel: optionalTrim(request.deviceModel),
    problemDescription: request.problemDescription.trim(),
    source: optionalTrim(request.source),
    estimatedPrice: request.estimatedPrice,
    finalPrice: request.finalPrice,
    diagnosis: optionalTrim(request.diagnosis),
    workPerformed: optionalTrim(request.workPerformed),
    technicianNotes: optionalTrim(request.technicianNotes)
  };
}

function optionalTrim(value?: string) {
  const trimmed = value?.trim();
  return trimmed ? trimmed : undefined;
}
