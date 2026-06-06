import type { Assignee } from "./user";
import type { LeadStatus } from "./lead";

export type Device = {
  id: number;
  companyId: number;
  clientId: number;
  category: string | null;
  brand: string | null;
  model: string | null;
  serialNumber: string | null;
  imei: string | null;
  color: string | null;
  notes: string | null;
  displayName: string;
  repairCount: number;
  createdAt: string;
  updatedAt: string;
};

export type DeviceRequest = {
  category?: string;
  brand?: string;
  model?: string;
  serialNumber?: string;
  imei?: string;
  color?: string;
  notes?: string;
};

export type DeviceRepairHistoryItem = {
  id: number;
  customerName: string;
  customerPhone: string;
  problemDescription: string;
  status: LeadStatus;
  estimatedPrice: number | null;
  finalPrice: number | null;
  effectivePrice: number | null;
  assignees: Assignee[];
  createdAt: string;
  completedAt: string | null;
  cancelledAt: string | null;
};
