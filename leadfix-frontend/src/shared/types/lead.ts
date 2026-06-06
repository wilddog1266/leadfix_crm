import type { PageResponse } from "./api";
import type { Assignee } from "./user";

export type LeadStatus =
  | "NEW"
  | "RECEIVED"
  | "DIAGNOSIS"
  | "IN_PROGRESS"
  | "WAITING_PARTS"
  | "READY"
  | "COMPLETED"
  | "CANCELLED";

export type Lead = {
  id: number;
  companyId: number;
  clientId: number | null;
  deviceId: number | null;
  assignedToUserId: number | null;
  assignedToUserName: string | null;
  assignedToUserEmail: string | null;
  assignedToUserRole: string | null;
  assignees: Assignee[];
  customerName: string;
  customerPhone: string;
  deviceType: string;
  deviceModel: string | null;
  problemDescription: string;
  source: string | null;
  status: LeadStatus;
  estimatedPrice: number | null;
  finalPrice: number | null;
  effectivePrice: number | null;
  createdAt: string;
  updatedAt: string;
  completedAt: string | null;
  cancelledAt: string | null;
  diagnosis: string | null;
  workPerformed: string | null;
  technicianNotes: string | null;
  archived: boolean;
  archivedAt: string | null;
};

export type LeadPublicLink = {
  token: string;
  path: string;
};

export type PublicRepairStatus = {
  customerName: string;
  deviceType: string;
  deviceModel: string | null;
  status: LeadStatus;
  createdAt: string;
  updatedAt: string;
  completedAt: string | null;
  cancelledAt: string | null;
};

export type LeadRequest = {
  clientId?: number;
  deviceId?: number;
  assignedToUserId?: number;
  assigneeIds?: number[];
  customerName: string;
  customerPhone: string;
  deviceType: string;
  deviceModel?: string;
  problemDescription: string;
  source?: string;
  estimatedPrice?: number;
  finalPrice?: number;
  diagnosis?: string;
  workPerformed?: string;
  technicianNotes?: string;
};

export type RepairEventType =
  | "DEVICE_RECEIVED"
  | "DIAGNOSIS_STARTED"
  | "DIAGNOSIS_COMPLETED"
  | "WAITING_PARTS"
  | "REPAIR_STARTED"
  | "REPAIR_COMPLETED"
  | "QUALITY_CHECK"
  | "READY_FOR_PICKUP"
  | "CANCELLED"
  | "CUSTOM_NOTE";

export type RepairEvent = {
  id: number;
  leadId: number;
  type: RepairEventType;
  description: string | null;
  actorUserId: number | null;
  actorName: string | null;
  createdAt: string;
};

export type RepairEventRequest = {
  type: RepairEventType;
  description?: string;
};

export type RepairEventUpdateRequest = {
  description?: string;
};

export type LeadPage = PageResponse<Lead>;
