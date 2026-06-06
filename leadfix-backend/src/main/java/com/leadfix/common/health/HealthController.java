package com.leadfix.common.health;

import com.leadfix.common.response.ApiResponse;
import java.time.Instant;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/health")
public class HealthController {

    @GetMapping
    public ApiResponse<HealthStatus> health() {
        return ApiResponse.ok(new HealthStatus("UP", "leadfix-backend", Instant.now()));
    }

    public record HealthStatus(String status, String service, Instant checkedAt) {
    }
}
