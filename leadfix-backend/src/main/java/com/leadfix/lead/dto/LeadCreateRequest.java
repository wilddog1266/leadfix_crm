package com.leadfix.lead.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;

public record LeadCreateRequest(
        Long clientId,
        Long deviceId,
        Long assignedToUserId,
        List<Long> assigneeIds,
        @NotBlank @Size(min = 2, max = 120) String customerName,
        @NotBlank @Size(min = 5, max = 30) String customerPhone,
        @NotBlank @Size(min = 2, max = 80) String deviceType,
        @Size(max = 120) String deviceModel,
        @NotBlank @Size(min = 5, max = 2000) String problemDescription,
        @Size(max = 80) String source,
        @DecimalMin("0.00") BigDecimal estimatedPrice,
        @DecimalMin("0.00") BigDecimal finalPrice,
        @Size(max = 2000) String diagnosis,
        @Size(max = 2000) String workPerformed,
        @Size(max = 2000) String technicianNotes
) {
}
