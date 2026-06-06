package com.leadfix.lead.dto;

import com.leadfix.lead.entity.LeadStatus;
import jakarta.validation.constraints.NotNull;

public record LeadStatusUpdateRequest(
        @NotNull LeadStatus status
) {
}
