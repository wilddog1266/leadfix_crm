package com.leadfix.repair.dto;

import jakarta.validation.constraints.Size;

public record RepairEventUpdateRequest(
        @Size(max = 2000) String description
) {
}
