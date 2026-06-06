package com.leadfix.telegram.service;

import com.leadfix.telegram.config.TelegramProperties;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

@Service
public class TelegramMiniAppLinkService {

    private static final Pattern SAFE_START_PARAM = Pattern.compile("[A-Za-z0-9_-]{1,128}");

    private final TelegramProperties properties;

    public TelegramMiniAppLinkService(TelegramProperties properties) {
        this.properties = properties;
    }

    public Optional<String> leadUrl(Long leadId) {
        if (leadId == null || leadId <= 0) {
            return Optional.empty();
        }
        return startAppUrl("lead_" + leadId);
    }

    public Optional<String> repairStatusUrl(String publicStatusToken) {
        if (publicStatusToken == null || publicStatusToken.isBlank()) {
            return Optional.empty();
        }
        return startAppUrl("repair_" + publicStatusToken.trim());
    }

    public Optional<String> telegramInviteUrl(String inviteToken) {
        if (inviteToken == null || inviteToken.isBlank()) {
            return Optional.empty();
        }
        return startAppUrl("link_" + inviteToken.trim());
    }

    public Optional<String> routeUrl(String route) {
        if (!"dashboard".equals(route) && !"leads".equals(route) && !"reminders".equals(route)) {
            return Optional.empty();
        }
        return startAppUrl(route);
    }

    public Optional<String> startAppUrl(String startParam) {
        Optional<String> sanitizedBaseUrl = sanitizedMiniAppBaseUrl();
        if (sanitizedBaseUrl.isEmpty() || startParam == null) {
            return Optional.empty();
        }

        String normalizedStartParam = startParam.trim();
        if (!SAFE_START_PARAM.matcher(normalizedStartParam).matches()) {
            return Optional.empty();
        }

        return Optional.of(buildStartAppUrl(sanitizedBaseUrl.orElseThrow(), normalizedStartParam));
    }

    public Optional<String> configuredMiniAppBaseUrl() {
        return sanitizedMiniAppBaseUrl();
    }

    public String configuredMiniAppMode() {
        return sanitizedMiniAppBaseUrl()
                .map(this::detectMiniAppMode)
                .orElse("not-configured");
    }

    private String buildStartAppUrl(String baseUrl, String startParam) {
        URI uri = URI.create(baseUrl);
        String encodedStartParam = URLEncoder.encode(startParam, StandardCharsets.UTF_8);
        List<String> queryParts = new ArrayList<>();

        if (uri.getRawQuery() != null && !uri.getRawQuery().isBlank()) {
            for (String part : uri.getRawQuery().split("&")) {
                if (part.isBlank() || part.startsWith("startapp=")) {
                    continue;
                }
                queryParts.add(part);
            }
        }

        queryParts.add("startapp=" + encodedStartParam);
        String query = String.join("&", queryParts);
        String path = uri.getRawPath() == null ? "" : uri.getRawPath();
        String fragment = uri.getRawFragment() == null ? "" : "#" + uri.getRawFragment();
        String authority = uri.getRawAuthority() == null ? "" : "//" + uri.getRawAuthority();

        return uri.getScheme() + ":" + authority + path + "?" + query + fragment;
    }

    private Optional<String> sanitizedMiniAppBaseUrl() {
        String baseUrl = properties.getMiniAppUrl();
        if (baseUrl == null || baseUrl.isBlank()) {
            return Optional.empty();
        }

        String trimmed = baseUrl.trim();
        try {
            URI uri = URI.create(trimmed);
            String scheme = uri.getScheme();
            String host = uri.getHost();
            if (scheme == null || host == null) {
                return Optional.empty();
            }
            if (!"https".equalsIgnoreCase(scheme) && !"http".equalsIgnoreCase(scheme)) {
                return Optional.empty();
            }
            return Optional.of(trimmed);
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    private String detectMiniAppMode(String baseUrl) {
        URI uri = URI.create(baseUrl);
        String path = uri.getPath();
        if (path == null || path.isBlank() || "/".equals(path)) {
            return "main-bot";
        }
        String[] segments = path.split("/");
        int nonEmptySegments = 0;
        for (String segment : segments) {
            if (!segment.isBlank()) {
                nonEmptySegments += 1;
            }
        }
        return nonEmptySegments <= 1 ? "main-bot" : "short-name";
    }
}
