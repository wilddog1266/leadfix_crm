package com.leadfix.client.dto;

import java.time.Instant;

public record ClientResponse(
        Long id,
        Long companyId,
        String fullName,
        String phone,
        String email,
        String source,
        String notes,
        boolean archived,
        Instant archivedAt,
        Instant createdAt,
        Instant updatedAt
) {
}
