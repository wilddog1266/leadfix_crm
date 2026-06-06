package com.leadfix.note.dto;

import java.time.Instant;

public record LeadNoteResponse(
        Long id,
        Long companyId,
        Long leadId,
        Long authorUserId,
        String content,
        Instant createdAt,
        Instant updatedAt
) {
}
