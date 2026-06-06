import type { PageResponse } from "./api";

export type ActivityType =
  | "LEAD_CREATED"
  | "LEAD_UPDATED"
  | "LEAD_STATUS_CHANGED"
  | "LEAD_DELETED"
  | "NOTE_CREATED"
  | "NOTE_UPDATED"
  | "NOTE_DELETED"
  | "CLIENT_CREATED"
  | "CLIENT_UPDATED"
  | "CLIENT_DELETED"
  | "CLIENT_ARCHIVED"
  | "CLIENT_RESTORED"
  | "REMINDER_CREATED"
  | "REMINDER_UPDATED"
  | "REMINDER_COMPLETED"
  | "REMINDER_CANCELLED"
  | "REMINDER_REOPENED"
  | "REMINDER_DELETED"
  | "REMINDER_NOTIFICATION_SENT"
  | "REMINDER_NOTIFICATION_FAILED"
  | "ATTACHMENT_UPLOADED"
  | "ATTACHMENT_DELETED"
  | "DEVICE_CREATED"
  | "DEVICE_UPDATED"
  | "DEVICE_DELETED"
  | "REPAIR_EVENT_ADDED";

export type Activity = {
  id: number;
  companyId: number;
  leadId: number | null;
  clientId: number | null;
  actorUserId: number | null;
  type: ActivityType;
  message: string;
  metadataJson: string | null;
  createdAt: string;
  actorName: string | null;
  actorEmail: string | null;
  leadTitle: string | null;
  leadCustomerName: string | null;
  leadCustomerPhone: string | null;
  clientName: string | null;
  clientPhone: string | null;
  reminderTitle: string | null;
  reminderDueAt: string | null;
};

export type ActivityPage = PageResponse<Activity>;
