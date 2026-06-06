package com.leadfix.device.dto;

import java.time.Instant;

public record DeviceResponse(
        Long id,
        Long companyId,
        Long clientId,
        String category,
        String brand,
        String model,
        String serialNumber,
        String imei,
        String color,
        String notes,
        String displayName,
        long repairCount,
        Instant createdAt,
        Instant updatedAt
) {
}
