package com.leadfix.lead.dto;

import com.leadfix.lead.entity.LeadStatus;
import java.time.Instant;

public record PublicRepairStatusResponse(
        String customerName,
        String deviceType,
        String deviceModel,
        String deviceBrand,
        String deviceCategory,
        LeadStatus status,
        Instant createdAt,
        Instant updatedAt,
        Instant completedAt,
        Instant cancelledAt
) {
}
