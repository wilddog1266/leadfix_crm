import type { PageResponse } from "./api";

export type Client = {
  id: number;
  companyId: number;
  fullName: string;
  phone: string;
  email: string | null;
  source: string | null;
  notes: string | null;
  archived: boolean;
  archivedAt: string | null;
  createdAt: string;
  updatedAt: string;
};

export type ClientRequest = {
  fullName: string;
  phone: string;
  email?: string;
  source?: string;
  notes?: string;
};

export type ClientPage = PageResponse<Client>;
