import type { PageResponse } from "./api";

export type LeadStatus =
  | "NEW"
  | "RECEIVED"
  | "DIAGNOSIS"
  | "IN_PROGRESS"
  | "WAITING_PARTS"
  | "READY"
  | "COMPLETED"
  | "CANCELLED";

export type DashboardSummary = {
  newLeads: number;
  receivedLeads: number;
  diagnosisLeads: number;
  inProgressLeads: number;
  waitingPartsLeads: number;
  readyLeads: number;
  completedLeads: number;
  cancelledLeads: number;
  overdueReminders: number;
  dueTodayReminders: number;
  totalClients: number;
  estimatedRevenue: number;
  completedRevenue: number;
};

export type LeadStatusDistributionItem = {
  status: LeadStatus;
  count: number;
};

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
  | "REMINDER_CREATED"
  | "REMINDER_UPDATED"
  | "REMINDER_COMPLETED"
  | "REMINDER_CANCELLED"
  | "REMINDER_REOPENED"
  | "REMINDER_DELETED"
  | "REMINDER_NOTIFICATION_SENT"
  | "REMINDER_NOTIFICATION_FAILED";

export type RecentActivity = {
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

export type RecentActivitiesPage = PageResponse<RecentActivity>;
