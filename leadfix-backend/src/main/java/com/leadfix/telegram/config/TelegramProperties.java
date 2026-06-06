package com.leadfix.telegram.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.telegram")
public class TelegramProperties {

    private boolean enabled = false;
    private String botToken;
    private String chatId;
    private long reminderFixedDelayMs = 60_000L;
    private long reminderInitialDelayMs = 60_000L;
    private int timeoutSeconds = 5;
    private boolean authEnabled = false;
    private long authMaxAgeSeconds = 86_400L;
    private String miniAppUrl;
    private boolean debugLinksEnabled = false;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public String getBotToken() {
        return botToken;
    }

    public void setBotToken(String botToken) {
        this.botToken = botToken;
    }

    public String getChatId() {
        return chatId;
    }

    public void setChatId(String chatId) {
        this.chatId = chatId;
    }

    public long getReminderFixedDelayMs() {
        return reminderFixedDelayMs;
    }

    public void setReminderFixedDelayMs(long reminderFixedDelayMs) {
        this.reminderFixedDelayMs = reminderFixedDelayMs;
    }

    public long getReminderInitialDelayMs() {
        return reminderInitialDelayMs;
    }

    public void setReminderInitialDelayMs(long reminderInitialDelayMs) {
        this.reminderInitialDelayMs = reminderInitialDelayMs;
    }

    public int getTimeoutSeconds() {
        return timeoutSeconds;
    }

    public void setTimeoutSeconds(int timeoutSeconds) {
        this.timeoutSeconds = timeoutSeconds;
    }

    public boolean isAuthEnabled() {
        return authEnabled;
    }

    public void setAuthEnabled(boolean authEnabled) {
        this.authEnabled = authEnabled;
    }

    public long getAuthMaxAgeSeconds() {
        return authMaxAgeSeconds;
    }

    public void setAuthMaxAgeSeconds(long authMaxAgeSeconds) {
        this.authMaxAgeSeconds = authMaxAgeSeconds;
    }

    public String getMiniAppUrl() {
        return miniAppUrl;
    }

    public void setMiniAppUrl(String miniAppUrl) {
        this.miniAppUrl = miniAppUrl;
    }

    public boolean isDebugLinksEnabled() {
        return debugLinksEnabled;
    }

    public void setDebugLinksEnabled(boolean debugLinksEnabled) {
        this.debugLinksEnabled = debugLinksEnabled;
    }

    public boolean hasRequiredSettings() {
        return botToken != null && !botToken.isBlank() && chatId != null && !chatId.isBlank();
    }

    public boolean hasAuthSettings() {
        return botToken != null && !botToken.isBlank();
    }
}
