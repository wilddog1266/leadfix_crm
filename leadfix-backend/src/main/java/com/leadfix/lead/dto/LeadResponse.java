package com.leadfix.lead.dto;

import com.leadfix.lead.entity.LeadStatus;
import com.leadfix.user.dto.AssigneeResponse;
import com.leadfix.user.entity.UserRole;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record LeadResponse(
        Long id,
        Long companyId,
        Long clientId,
        Long deviceId,
        Long assignedToUserId,
        String assignedToUserName,
        String assignedToUserEmail,
        UserRole assignedToUserRole,
        List<AssigneeResponse> assignees,
        String customerName,
        String customerPhone,
        String deviceType,
        String deviceModel,
        String problemDescription,
        String source,
        LeadStatus status,
        BigDecimal estimatedPrice,
        BigDecimal finalPrice,
        BigDecimal effectivePrice,
        Instant createdAt,
        Instant updatedAt,
        Instant completedAt,
        Instant cancelledAt,
        String diagnosis,
        String workPerformed,
        String technicianNotes,
        boolean archived,
        Instant archivedAt
) {
}
