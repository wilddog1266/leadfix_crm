import type { ActivityPage, ActivityType } from "../types/activity";
import { apiRequest } from "./client";

type ListLeadActivitiesParams = {
  type?: ActivityType;
  page?: number;
  size?: number;
  sort?: string;
};

type ListActivitiesParams = ListLeadActivitiesParams & {
  leadId?: number;
  clientId?: number;
  actorUserId?: number;
  createdFrom?: string;
  createdTo?: string;
};

export const activitiesApi = {
  list(params: ListActivitiesParams = {}) {
    const query = new URLSearchParams();

    if (params.leadId) {
      query.set("leadId", String(params.leadId));
    }

    if (params.clientId) {
      query.set("clientId", String(params.clientId));
    }

    if (params.actorUserId) {
      query.set("actorUserId", String(params.actorUserId));
    }

    if (params.type) {
      query.set("type", params.type);
    }

    if (params.createdFrom) {
      query.set("createdFrom", params.createdFrom);
    }

    if (params.createdTo) {
      query.set("createdTo", params.createdTo);
    }

    query.set("page", String(params.page ?? 0));
    query.set("size", String(params.size ?? 20));
    query.set("sort", params.sort ?? "createdAt,desc");

    return apiRequest<ActivityPage>(`/activities?${query.toString()}`);
  },

  listForLead(leadId: number, params: ListLeadActivitiesParams = {}) {
    const query = new URLSearchParams();

    if (params.type) {
      query.set("type", params.type);
    }

    query.set("page", String(params.page ?? 0));
    query.set("size", String(params.size ?? 20));
    query.set("sort", params.sort ?? "createdAt,desc");

    return apiRequest<ActivityPage>(`/leads/${leadId}/activities?${query.toString()}`);
  }
};
