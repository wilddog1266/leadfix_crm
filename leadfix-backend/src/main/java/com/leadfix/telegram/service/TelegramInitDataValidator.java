package com.leadfix.telegram.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.leadfix.auth.dto.TelegramWidgetAuthRequest;
import com.leadfix.telegram.config.TelegramProperties;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.stream.Collectors;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class TelegramInitDataValidator {

    private static final Logger log = LoggerFactory.getLogger(TelegramInitDataValidator.class);
    private static final String GENERIC_AUTH_ERROR = "Invalid Telegram authentication";
    private static final String HMAC_SHA256 = "HmacSHA256";

    private final TelegramProperties properties;
    private final ObjectMapper objectMapper;

    public TelegramInitDataValidator(TelegramProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
    }

    public ValidatedTelegramUser validate(String initData) {
        if (!properties.isAuthEnabled() || !properties.hasAuthSettings()) {
            logInvalid("disabled-or-unconfigured", Map.of(), null, false);
            throw invalid();
        }

        Map<String, String> params = parse(initData);
        boolean hashPresent = params.containsKey("hash");
        String receivedHash = params.remove("hash");
        if (receivedHash == null || receivedHash.isBlank()) {
            logInvalid("missing-hash", params, null, hashPresent);
            throw invalid();
        }

        Instant authDate = parseAuthDate(params.get("auth_date"));
        validateFreshAuthDate(authDate, params, hashPresent);

        String dataCheckString = params.entrySet()
                .stream()
                .sorted(Comparator.comparing(Map.Entry::getKey))
                .map(entry -> entry.getKey() + "=" + entry.getValue())
                .collect(Collectors.joining("\n"));

        byte[] secretKey = hmac("WebAppData".getBytes(StandardCharsets.UTF_8), properties.getBotToken());
        byte[] computedHash = hmac(secretKey, dataCheckString);
        if (!constantTimeEquals(receivedHash, computedHash)) {
            logInvalid("hash-mismatch", params, authDate, hashPresent);
            throw invalid();
        }

        return parseUser(params.get("user"), params.get("chat"));
    }

    public ValidatedTelegramUser validateWidget(TelegramWidgetAuthRequest request) {
        if (!properties.isAuthEnabled() || !properties.hasAuthSettings()) {
            logInvalid("disabled-or-unconfigured", Map.of(), null, false);
            throw invalid();
        }
        if (request == null || request.id() == null || request.id() <= 0 || request.hash() == null || request.hash().isBlank()) {
            throw invalid();
        }

        Map<String, String> params = new HashMap<>();
        params.put("id", String.valueOf(request.id()));
        putIfPresent(params, "first_name", request.firstName());
        putIfPresent(params, "last_name", request.lastName());
        putIfPresent(params, "username", request.username());
        putIfPresent(params, "photo_url", request.photoUrl());
        params.put("auth_date", String.valueOf(request.authDate()));

        Instant authDate = parseAuthDate(params.get("auth_date"));
        validateFreshAuthDate(authDate, params, true);

        String dataCheckString = params.entrySet()
                .stream()
                .sorted(Comparator.comparing(Map.Entry::getKey))
                .map(entry -> entry.getKey() + "=" + entry.getValue())
                .collect(Collectors.joining("\n"));

        byte[] computedHash = hmac(sha256(properties.getBotToken()), dataCheckString);
        if (!constantTimeEquals(request.hash(), computedHash)) {
            logInvalid("widget-hash-mismatch", params, authDate, true);
            throw invalid();
        }

        return new ValidatedTelegramUser(
                request.id(),
                request.id(),
                blankToNull(request.username()),
                blankToNull(request.firstName()),
                blankToNull(request.lastName()),
                blankToNull(request.photoUrl())
        );
    }

    private Map<String, String> parse(String initData) {
        if (initData == null || initData.isBlank()) {
            throw invalid();
        }

        Map<String, String> params = new HashMap<>();
        for (String pair : initData.split("&")) {
            int separator = pair.indexOf('=');
            if (separator <= 0) {
                throw invalid();
            }

            String key = decode(pair.substring(0, separator));
            String value = decode(pair.substring(separator + 1));
            if (key.isBlank() || params.put(key, value) != null) {
                throw invalid();
            }
        }
        return params;
    }

    private String decode(String value) {
        try {
            return URLDecoder.decode(value, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException ex) {
            throw invalid();
        }
    }

    private void putIfPresent(Map<String, String> params, String key, String value) {
        if (value != null) {
            params.put(key, value);
        }
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value;
    }

    private Instant parseAuthDate(String value) {
        try {
            return Instant.ofEpochSecond(Long.parseLong(value));
        } catch (RuntimeException ex) {
            throw invalid();
        }
    }

    private void validateFreshAuthDate(Instant authDate, Map<String, String> params, boolean hashPresent) {
        try {
            long maxAgeSeconds = properties.getAuthMaxAgeSeconds();
            if (maxAgeSeconds <= 0 || authDate.plusSeconds(maxAgeSeconds).isBefore(Instant.now())) {
                logInvalid("expired-auth-date", params, authDate, hashPresent);
                throw invalid();
            }
        } catch (InvalidTelegramAuthException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            logInvalid("invalid-auth-date", params, authDate, hashPresent);
            throw invalid();
        }
    }

    private ValidatedTelegramUser parseUser(String rawUser, String rawChat) {
        if (rawUser == null || rawUser.isBlank()) {
            throw invalid();
        }

        try {
            JsonNode user = objectMapper.readTree(rawUser);
            long id = user.path("id").asLong(0L);
            if (id <= 0) {
                throw invalid();
            }

            Long chatId = parseChatId(rawChat);
            return new ValidatedTelegramUser(
                    id,
                    chatId == null ? id : chatId,
                    textOrNull(user, "username"),
                    textOrNull(user, "first_name"),
                    textOrNull(user, "last_name"),
                    textOrNull(user, "photo_url")
            );
        } catch (InvalidTelegramAuthException ex) {
            throw ex;
        } catch (RuntimeException | java.io.IOException ex) {
            logInvalid("invalid-user-json", Map.of(), null, true);
            throw invalid();
        }
    }

    private Long parseChatId(String rawChat) {
        if (rawChat == null || rawChat.isBlank()) {
            return null;
        }

        try {
            JsonNode chat = objectMapper.readTree(rawChat);
            long id = chat.path("id").asLong(0L);
            return id == 0L ? null : id;
        } catch (RuntimeException | java.io.IOException ex) {
            return null;
        }
    }

    private String textOrNull(JsonNode node, String field) {
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        String text = value.asText();
        return text == null || text.isBlank() ? null : text;
    }

    private byte[] hmac(byte[] key, String data) {
        try {
            Mac mac = Mac.getInstance(HMAC_SHA256);
            mac.init(new SecretKeySpec(key, HMAC_SHA256));
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ex) {
            throw invalid();
        }
    }

    private byte[] sha256(String data) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(data.getBytes(StandardCharsets.UTF_8));
        } catch (Exception ex) {
            throw invalid();
        }
    }

    private boolean constantTimeEquals(String receivedHash, byte[] computedHash) {
        try {
            byte[] receivedBytes = HexFormat.of().parseHex(receivedHash);
            return MessageDigest.isEqual(receivedBytes, computedHash);
        } catch (IllegalArgumentException ex) {
            throw invalid();
        }
    }

    private void logInvalid(String reason, Map<String, String> params, Instant authDate, boolean hashPresent) {
        if (!log.isDebugEnabled()) {
            return;
        }

        Long authDateAgeSeconds = authDate == null ? null : Instant.now().getEpochSecond() - authDate.getEpochSecond();
        log.debug(
                "Telegram auth rejected: reason={}, authEnabled={}, botTokenConfigured={}, hashPresent={}, keys={}, authDateAgeSeconds={}",
                reason,
                properties.isAuthEnabled(),
                properties.hasAuthSettings(),
                hashPresent,
                params.keySet().stream().sorted().toList(),
                authDateAgeSeconds
        );
    }

    private InvalidTelegramAuthException invalid() {
        return new InvalidTelegramAuthException();
    }

    public record ValidatedTelegramUser(
            long id,
            long chatId,
            String username,
            String firstName,
            String lastName,
            String photoUrl
    ) {
    }
}
