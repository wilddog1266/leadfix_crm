import type { Reminder, ReminderPage, ReminderRequest, ReminderStatus } from "../types/reminder";
import { apiBlobRequest, apiRequest } from "./client";

type ListRemindersParams = {
  status?: ReminderStatus | "";
  overdue?: boolean;
  leadId?: number;
  clientId?: number;
  dueFrom?: string;
  dueTo?: string;
  page?: number;
  size?: number;
  sort?: string;
};

export const remindersApi = {
  list(params: ListRemindersParams = {}) {
    const query = buildRemindersQuery(params);

    return apiRequest<ReminderPage>(`/reminders?${query.toString()}`);
  },

  exportCsv(params: ListRemindersParams = {}) {
    const query = buildRemindersQuery(params, false);
    return apiBlobRequest(`/reminders/export?${query.toString()}`);
  },

  create(request: ReminderRequest) {
    return apiRequest<Reminder>("/reminders", {
      method: "POST",
      body: cleanReminderRequest(request)
    });
  },

  update(id: number, request: ReminderRequest) {
    return apiRequest<Reminder>(`/reminders/${id}`, {
      method: "PUT",
      body: cleanReminderRequest(request)
    });
  },

  updateStatus(id: number, status: ReminderStatus) {
    return apiRequest<Reminder>(`/reminders/${id}/status`, {
      method: "PATCH",
      body: { status }
    });
  },

  delete(id: number) {
    return apiRequest<void>(`/reminders/${id}`, {
      method: "DELETE"
    });
  }
};

function buildRemindersQuery(params: ListRemindersParams, includePaging = true) {
  const query = new URLSearchParams();

  if (params.status) {
    query.set("status", params.status);
  }

  if (params.overdue !== undefined) {
    query.set("overdue", String(params.overdue));
  }

  if (params.leadId) {
    query.set("leadId", String(params.leadId));
  }

  if (params.clientId) {
    query.set("clientId", String(params.clientId));
  }

  if (params.dueFrom) {
    query.set("dueFrom", params.dueFrom);
  }

  if (params.dueTo) {
    query.set("dueTo", params.dueTo);
  }

  if (includePaging) {
    query.set("page", String(params.page ?? 0));
    query.set("size", String(params.size ?? 20));
  }
  query.set("sort", params.sort ?? "dueAt,asc");

  return query;
}

function cleanReminderRequest(request: ReminderRequest): ReminderRequest {
  return {
    leadId: request.leadId,
    clientId: request.clientId,
    assignedToUserId: request.assignedToUserId,
    assigneeIds: request.assigneeIds,
    title: request.title.trim(),
    description: optionalTrim(request.description),
    dueAt: request.dueAt
  };
}

function optionalTrim(value?: string) {
  const trimmed = value?.trim();
  return trimmed ? trimmed : undefined;
}
