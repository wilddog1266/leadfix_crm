package com.leadfix.reminder.dto;

import com.leadfix.reminder.entity.ReminderStatus;
import com.leadfix.user.dto.AssigneeResponse;
import com.leadfix.user.entity.UserRole;
import java.time.Instant;
import java.util.List;

public record ReminderResponse(
        Long id,
        Long companyId,
        Long leadId,
        Long clientId,
        Long assignedToUserId,
        String assignedToUserName,
        String assignedToUserEmail,
        UserRole assignedToUserRole,
        List<AssigneeResponse> assignees,
        String title,
        String description,
        Instant dueAt,
        ReminderStatus status,
        Instant completedAt,
        Instant notificationSentAt,
        String notificationError,
        int notificationAttempts,
        Long createdByUserId,
        Instant createdAt,
        Instant updatedAt
) {
}
