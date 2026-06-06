import type { LeadAttachment } from "../types/attachment";
import { apiBlobRequest, apiFormRequest, apiRequest } from "./client";

export const attachmentsApi = {
  list(leadId: number) {
    return apiRequest<LeadAttachment[]>(`/leads/${leadId}/attachments`);
  },

  upload(leadId: number, file: File) {
    const formData = new FormData();
    formData.append("file", file);
    return apiFormRequest<LeadAttachment>(`/leads/${leadId}/attachments`, formData);
  },

  download(leadId: number, attachmentId: number) {
    return apiBlobRequest(`/leads/${leadId}/attachments/${attachmentId}/download`);
  },

  delete(leadId: number, attachmentId: number) {
    return apiRequest<void>(`/leads/${leadId}/attachments/${attachmentId}`, {
      method: "DELETE"
    });
  }
};
