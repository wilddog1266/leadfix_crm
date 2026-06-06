package com.leadfix.telegram.controller;

import com.leadfix.common.response.ApiResponse;
import com.leadfix.telegram.config.TelegramProperties;
import com.leadfix.telegram.dto.TelegramPublicConfigResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/public/telegram")
public class TelegramPublicConfigController {

    private final TelegramProperties properties;

    public TelegramPublicConfigController(TelegramProperties properties) {
        this.properties = properties;
    }

    @GetMapping("/config")
    public ApiResponse<TelegramPublicConfigResponse> config() {
        return ApiResponse.ok(new TelegramPublicConfigResponse(normalize(properties.getMiniAppUrl())));
    }

    private String normalize(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
