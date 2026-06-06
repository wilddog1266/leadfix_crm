package com.leadfix.telegram.controller;

import com.leadfix.telegram.service.TelegramMiniAppLinkService;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/debug/telegram")
@ConditionalOnProperty(prefix = "app.telegram", name = "debug-links-enabled", havingValue = "true")
public class TelegramDebugController {

    private final TelegramMiniAppLinkService linkService;

    public TelegramDebugController(TelegramMiniAppLinkService linkService) {
        this.linkService = linkService;
    }

    @GetMapping("/links")
    public TelegramDebugLinksResponse links(
            @RequestParam(required = false) Long leadId,
            @RequestParam(required = false) String repairToken,
            @RequestParam(required = false) String route
    ) {
        return new TelegramDebugLinksResponse(
                linkService.configuredMiniAppBaseUrl().orElse(null),
                linkService.configuredMiniAppMode(),
                leadId,
                linkService.leadUrl(leadId).orElse(null),
                repairToken,
                linkService.repairStatusUrl(repairToken).orElse(null),
                route,
                linkService.routeUrl(route).orElse(null)
        );
    }

    public record TelegramDebugLinksResponse(
            String configuredBaseUrl,
            String configuredMode,
            Long leadId,
            String leadUrl,
            String repairToken,
            String repairStatusUrl,
            String route,
            String routeUrl
    ) {
    }
}
