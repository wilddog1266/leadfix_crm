package com.leadfix.reminder.dto;

import com.leadfix.reminder.entity.ReminderStatus;
import jakarta.validation.constraints.NotNull;

public record ReminderStatusUpdateRequest(
        @NotNull ReminderStatus status
) {
}
