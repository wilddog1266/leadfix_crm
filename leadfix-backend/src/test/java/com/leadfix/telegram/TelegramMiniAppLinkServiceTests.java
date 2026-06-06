package com.leadfix.telegram;

import com.leadfix.telegram.config.TelegramProperties;
import com.leadfix.telegram.service.TelegramMiniAppLinkService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TelegramMiniAppLinkServiceTests {

    private TelegramProperties properties;
    private TelegramMiniAppLinkService linkService;

    @BeforeEach
    void setUp() {
        properties = new TelegramProperties();
        properties.setMiniAppUrl("https://t.me/LeadFixWorkspaceBot/app");
        linkService = new TelegramMiniAppLinkService(properties);
    }

    @Test
    void buildsEntityStartAppUrls() {
        assertThat(linkService.leadUrl(123L))
                .contains("https://t.me/LeadFixWorkspaceBot/app?startapp=lead_123");
        assertThat(linkService.repairStatusUrl("abc-123_token"))
                .contains("https://t.me/LeadFixWorkspaceBot/app?startapp=repair_abc-123_token");
    }

    @Test
    void buildsKnownRouteStartAppUrls() {
        assertThat(linkService.routeUrl("dashboard"))
                .contains("https://t.me/LeadFixWorkspaceBot/app?startapp=dashboard");
        assertThat(linkService.routeUrl("leads"))
                .contains("https://t.me/LeadFixWorkspaceBot/app?startapp=leads");
        assertThat(linkService.routeUrl("reminders"))
                .contains("https://t.me/LeadFixWorkspaceBot/app?startapp=reminders");
    }

    @Test
    void appendsStartAppToBaseUrlWithExistingQuery() {
        properties.setMiniAppUrl("https://t.me/LeadFixWorkspaceBot/app?mode=compact");

        assertThat(linkService.leadUrl(7L))
                .contains("https://t.me/LeadFixWorkspaceBot/app?mode=compact&startapp=lead_7");
    }

    @Test
    void supportsMainBotMiniAppUrlMode() {
        properties.setMiniAppUrl("https://t.me/LeadFixWorkspaceBot");

        assertThat(linkService.routeUrl("dashboard"))
                .contains("https://t.me/LeadFixWorkspaceBot?startapp=dashboard");
        assertThat(linkService.configuredMiniAppMode()).isEqualTo("main-bot");
    }

    @Test
    void detectsShortNameMiniAppUrlMode() {
        assertThat(linkService.configuredMiniAppMode()).isEqualTo("short-name");
    }

    @Test
    void replacesExistingStartAppQueryParamInsteadOfDuplicatingIt() {
        properties.setMiniAppUrl("https://t.me/LeadFixWorkspaceBot/app?mode=compact&startapp=old_value");

        assertThat(linkService.leadUrl(7L))
                .contains("https://t.me/LeadFixWorkspaceBot/app?mode=compact&startapp=lead_7");
    }

    @Test
    void rejectsMalformedStartParamsAndInvalidIds() {
        assertThat(linkService.startAppUrl("lead_../admin")).isEmpty();
        assertThat(linkService.startAppUrl("lead 123")).isEmpty();
        assertThat(linkService.leadUrl(0L)).isEmpty();
        assertThat(linkService.routeUrl("settings")).isEmpty();
    }

    @Test
    void returnsEmptyWhenMiniAppUrlIsNotConfigured() {
        properties.setMiniAppUrl("");

        assertThat(linkService.leadUrl(1L)).isEmpty();
        assertThat(linkService.configuredMiniAppBaseUrl()).isEmpty();
    }

    @Test
    void rejectsMalformedBaseUrls() {
        properties.setMiniAppUrl("not-a-url");

        assertThat(linkService.leadUrl(1L)).isEmpty();
        assertThat(linkService.configuredMiniAppBaseUrl()).isEmpty();
    }
}
