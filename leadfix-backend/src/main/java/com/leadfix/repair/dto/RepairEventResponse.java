package com.leadfix.repair.dto;

import com.leadfix.repair.entity.RepairEventType;
import java.time.Instant;

public record RepairEventResponse(
        Long id,
        Long leadId,
        RepairEventType type,
        String description,
        Long actorUserId,
        String actorName,
        Instant createdAt
) {
}
