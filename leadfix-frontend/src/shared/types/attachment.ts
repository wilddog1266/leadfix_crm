export type LeadAttachment = {
  id: number;
  leadId: number;
  originalFileName: string;
  contentType: string;
  sizeBytes: number;
  createdAt: string;
  uploadedByUserName: string | null;
  uploadedByUserEmail: string | null;
};
