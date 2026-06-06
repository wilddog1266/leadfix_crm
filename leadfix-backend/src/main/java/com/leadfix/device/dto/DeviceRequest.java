package com.leadfix.device.dto;

import jakarta.validation.constraints.Size;

public record DeviceRequest(
        @Size(max = 80) String category,
        @Size(max = 80) String brand,
        @Size(max = 120) String model,
        @Size(max = 120) String serialNumber,
        @Size(max = 30) String imei,
        @Size(max = 40) String color,
        @Size(max = 2000) String notes
) {
}
