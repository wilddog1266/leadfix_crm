package com.leadfix.reminder.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public record ReminderUpdateRequest(
        Long leadId,
        Long clientId,
        Long assignedToUserId,
        List<Long> assigneeIds,
        @NotBlank @Size(min = 2, max = 160) String title,
        @Size(max = 2000) String description,
        @NotNull Instant dueAt
) {
}
