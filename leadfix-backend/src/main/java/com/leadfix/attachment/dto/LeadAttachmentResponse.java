package com.leadfix.attachment.dto;

import java.time.Instant;

public record LeadAttachmentResponse(
        Long id,
        Long leadId,
        String originalFileName,
        String contentType,
        long sizeBytes,
        Instant createdAt,
        String uploadedByUserName,
        String uploadedByUserEmail
) {
}
