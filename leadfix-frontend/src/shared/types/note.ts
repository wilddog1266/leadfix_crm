export type LeadNote = {
  id: number;
  companyId: number;
  leadId: number;
  authorUserId: number;
  content: string;
  createdAt: string;
  updatedAt: string;
};

export type LeadNoteRequest = {
  content: string;
};
