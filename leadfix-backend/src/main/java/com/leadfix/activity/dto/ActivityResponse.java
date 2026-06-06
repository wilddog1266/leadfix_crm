package com.leadfix.activity.dto;

import com.leadfix.activity.entity.ActivityType;
import java.time.Instant;

public record ActivityResponse(
        Long id,
        Long companyId,
        Long leadId,
        Long clientId,
        Long actorUserId,
        ActivityType type,
        String message,
        String metadataJson,
        Instant createdAt,
        String actorName,
        String actorEmail,
        String leadTitle,
        String leadCustomerName,
        String leadCustomerPhone,
        String clientName,
        String clientPhone,
        String reminderTitle,
        Instant reminderDueAt
) {
}
