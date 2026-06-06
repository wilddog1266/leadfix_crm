package com.leadfix.repair.dto;

import com.leadfix.repair.entity.RepairEventType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RepairEventRequest(
        @NotNull RepairEventType type,
        @Size(max = 2000) String description
) {
}
