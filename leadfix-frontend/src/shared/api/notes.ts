import type { LeadNote, LeadNoteRequest } from "../types/note";
import { apiRequest } from "./client";

export const notesApi = {
  list(leadId: number) {
    return apiRequest<LeadNote[]>(`/leads/${leadId}/notes`);
  },

  create(leadId: number, request: LeadNoteRequest) {
    return apiRequest<LeadNote>(`/leads/${leadId}/notes`, {
      method: "POST",
      body: cleanNoteRequest(request)
    });
  },

  update(leadId: number, noteId: number, request: LeadNoteRequest) {
    return apiRequest<LeadNote>(`/leads/${leadId}/notes/${noteId}`, {
      method: "PUT",
      body: cleanNoteRequest(request)
    });
  },

  delete(leadId: number, noteId: number) {
    return apiRequest<void>(`/leads/${leadId}/notes/${noteId}`, {
      method: "DELETE"
    });
  }
};

function cleanNoteRequest(request: LeadNoteRequest): LeadNoteRequest {
  return {
    content: request.content.trim()
  };
}
