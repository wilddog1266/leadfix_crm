import type { PageResponse } from "./api";
import type { Assignee } from "./user";

export type ReminderStatus = "OPEN" | "COMPLETED" | "CANCELLED";

export type Reminder = {
  id: number;
  companyId: number;
  leadId: number | null;
  clientId: number | null;
  assignedToUserId: number | null;
  assignedToUserName: string | null;
  assignedToUserEmail: string | null;
  assignedToUserRole: string | null;
  assignees: Assignee[];
  title: string;
  description: string | null;
  dueAt: string;
  status: ReminderStatus;
  completedAt: string | null;
  notificationSentAt: string | null;
  notificationError: string | null;
  notificationAttempts: number;
  createdByUserId: number;
  createdAt: string;
  updatedAt: string;
};

export type ReminderRequest = {
  leadId?: number;
  clientId?: number;
  assignedToUserId?: number;
  assigneeIds?: number[];
  title: string;
  description?: string;
  dueAt: string;
};

export type ReminderPage = PageResponse<Reminder>;
