package com.leadfix.device.dto;

import com.leadfix.lead.entity.LeadStatus;
import com.leadfix.user.dto.AssigneeResponse;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record DeviceRepairHistoryItem(
        Long id,
        String customerName,
        String customerPhone,
        String problemDescription,
        LeadStatus status,
        BigDecimal estimatedPrice,
        BigDecimal finalPrice,
        BigDecimal effectivePrice,
        List<AssigneeResponse> assignees,
        Instant createdAt,
        Instant completedAt,
        Instant cancelledAt
) {
}
