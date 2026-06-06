package com.leadfix.auth.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.auth")
public class AuthCookieProperties {

    private String refreshCookieName = "leadfix_refresh_token";
    private String refreshCookiePath = "/api/auth";
    private boolean refreshCookieSecure = false;
    private boolean refreshCookieHttpOnly = true;
    private String refreshCookieSameSite = "Lax";
    private Integer refreshCookieMaxAgeDays;

    public String getRefreshCookieName() {
        return refreshCookieName;
    }

    public void setRefreshCookieName(String refreshCookieName) {
        this.refreshCookieName = refreshCookieName;
    }

    public String getRefreshCookiePath() {
        return refreshCookiePath;
    }

    public void setRefreshCookiePath(String refreshCookiePath) {
        this.refreshCookiePath = refreshCookiePath;
    }

    public boolean isRefreshCookieSecure() {
        return refreshCookieSecure;
    }

    public void setRefreshCookieSecure(boolean refreshCookieSecure) {
        this.refreshCookieSecure = refreshCookieSecure;
    }

    public boolean isRefreshCookieHttpOnly() {
        return refreshCookieHttpOnly;
    }

    public void setRefreshCookieHttpOnly(boolean refreshCookieHttpOnly) {
        this.refreshCookieHttpOnly = refreshCookieHttpOnly;
    }

    public String getRefreshCookieSameSite() {
        return refreshCookieSameSite;
    }

    public void setRefreshCookieSameSite(String refreshCookieSameSite) {
        this.refreshCookieSameSite = refreshCookieSameSite;
    }

    public Integer getRefreshCookieMaxAgeDays() {
        return refreshCookieMaxAgeDays;
    }

    public void setRefreshCookieMaxAgeDays(Integer refreshCookieMaxAgeDays) {
        this.refreshCookieMaxAgeDays = refreshCookieMaxAgeDays;
    }
}
