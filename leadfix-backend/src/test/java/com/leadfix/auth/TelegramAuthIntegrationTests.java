package com.leadfix.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.leadfix.user.entity.User;
import com.leadfix.user.repository.UserRepository;
import jakarta.servlet.http.Cookie;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:leadfixtelegramauth;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "leadfix.jwt.secret=test-secret-with-at-least-32-characters",
        "leadfix.jwt.issuer=leadfix-test",
        "leadfix.jwt.access-token-ttl-minutes=20",
        "leadfix.jwt.refresh-token-ttl-days=14",
        "app.rate-limit.enabled=false",
        "app.telegram.auth-enabled=true",
        "app.telegram.bot-token=test-telegram-bot-token",
        "app.telegram.auth-max-age-seconds=86400",
        "app.auth.refresh-cookie-name=leadfix_refresh_token",
        "app.auth.refresh-cookie-path=/api/auth",
        "app.auth.refresh-cookie-secure=false",
        "app.auth.refresh-cookie-http-only=true",
        "app.auth.refresh-cookie-same-site=Lax"
})
@AutoConfigureMockMvc
class TelegramAuthIntegrationTests {

    private static final String BOT_TOKEN = "test-telegram-bot-token";
    private static final String REFRESH_COOKIE_NAME = "leadfix_refresh_token";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Test
    void linkedTelegramUserCanLoginAndReceivesRefreshCookie() throws Exception {
        String accessToken = register("telegram-linked@example.com").get("accessToken").asText();
        String initData = initData(1001L, Instant.now().getEpochSecond(), "johnsmith");

        mockMvc.perform(post("/api/auth/telegram/link")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(initDataJson(initData)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.telegramLinked").value(true))
                .andExpect(jsonPath("$.data.telegramUsername").value("johnsmith"));
        assertThat(userRepository.findByEmailIgnoreCase("telegram-linked@example.com").orElseThrow().getTelegramChatId())
                .isEqualTo(1001L);

        mockMvc.perform(post("/api/auth/telegram")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(initDataJson(initData)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString(REFRESH_COOKIE_NAME + "=")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("HttpOnly")))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").doesNotExist())
                .andExpect(jsonPath("$.data.user.email").value("telegram-linked@example.com"))
                .andExpect(jsonPath("$.data.user.telegramLinked").value(true));
    }

    @Test
    void unlinkedTelegramUserCannotLogin() throws Exception {
        String initData = initData(1002L, Instant.now().getEpochSecond(), "unlinked");

        mockMvc.perform(post("/api/auth/telegram")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(initDataJson(initData)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("TELEGRAM_ACCOUNT_NOT_LINKED"));
    }

    @Test
    void linkedTelegramWidgetUserCanLogin() throws Exception {
        String accessToken = register("telegram-widget-linked@example.com").get("accessToken").asText();
        String initData = initData(1101L, Instant.now().getEpochSecond(), "widgetlinked");

        mockMvc.perform(post("/api/auth/telegram/link")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(initDataJson(initData)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/telegram/widget")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(telegramWidgetJson(telegramWidgetPayload(1101L, Instant.now().getEpochSecond(), "widgetlinked"))))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString(REFRESH_COOKIE_NAME + "=")))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").doesNotExist())
                .andExpect(jsonPath("$.data.user.email").value("telegram-widget-linked@example.com"))
                .andExpect(jsonPath("$.data.user.telegramLinked").value(true));
    }

    @Test
    void unknownTelegramWidgetUserCannotLogin() throws Exception {
        mockMvc.perform(post("/api/auth/telegram/widget")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(telegramWidgetJson(telegramWidgetPayload(1102L, Instant.now().getEpochSecond(), "widgetunknown"))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("TELEGRAM_ACCOUNT_NOT_LINKED"))
                .andExpect(jsonPath("$.message").value("Telegram account is not linked to any LeadFix user."));
    }

    @Test
    void invalidTelegramWidgetHashIsRejected() throws Exception {
        Map<String, String> payload = telegramWidgetPayload(1103L, Instant.now().getEpochSecond(), "widgetbad");
        payload.put("hash", "deadbeef");

        mockMvc.perform(post("/api/auth/telegram/widget")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(telegramWidgetJson(payload)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("INVALID_TELEGRAM_AUTH"));
    }

    @Test
    void expiredTelegramWidgetAuthDateIsRejected() throws Exception {
        mockMvc.perform(post("/api/auth/telegram/widget")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(telegramWidgetJson(telegramWidgetPayload(1104L, Instant.now().minusSeconds(90_000).getEpochSecond(), "widgetexpired"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("INVALID_TELEGRAM_AUTH"));
    }

    @Test
    void invalidTelegramHashIsRejected() throws Exception {
        String initData = initData(1003L, Instant.now().getEpochSecond(), "bad-hash")
                .replaceFirst("hash=[a-f0-9]+", "hash=deadbeef");

        mockMvc.perform(post("/api/auth/telegram")
                        .contentType(MediaType.APPLICATION_JSON)
                .content(initDataJson(initData)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("INVALID_TELEGRAM_AUTH"));
    }

    @Test
    void expiredTelegramInitDataIsRejected() throws Exception {
        String initData = initData(1004L, Instant.now().minusSeconds(90_000).getEpochSecond(), "expired");

        mockMvc.perform(post("/api/auth/telegram")
                        .contentType(MediaType.APPLICATION_JSON)
                .content(initDataJson(initData)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("INVALID_TELEGRAM_AUTH"));
    }

    @Test
    void missingTelegramHashIsRejected() throws Exception {
        String initData = initData(1005L, Instant.now().getEpochSecond(), "missing-hash")
                .replaceFirst("&hash=[a-f0-9]+", "");

        mockMvc.perform(post("/api/auth/telegram")
                        .contentType(MediaType.APPLICATION_JSON)
                .content(initDataJson(initData)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("INVALID_TELEGRAM_AUTH"));
    }

    @Test
    void linkEndpointRequiresJwt() throws Exception {
        String initData = initData(1008L, Instant.now().getEpochSecond(), "requires-jwt");

        mockMvc.perform(post("/api/auth/telegram/link")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(initDataJson(initData)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void authenticatedLinkWithInvalidTelegramAuthReturnsSpecificError() throws Exception {
        String accessToken = register("telegram-invalid-link@example.com").get("accessToken").asText();
        String initData = initData(1009L, Instant.now().getEpochSecond(), "invalid-link")
                .replaceFirst("hash=[a-f0-9]+", "hash=deadbeef");

        mockMvc.perform(post("/api/auth/telegram/link")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(initDataJson(initData)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("INVALID_TELEGRAM_AUTH"));
    }

    @Test
    void authenticatedUserCanLinkTelegramAccount() throws Exception {
        String accessToken = register("telegram-link@example.com").get("accessToken").asText();
        String initData = initData(1006L, Instant.now().getEpochSecond(), "link-user");

        mockMvc.perform(post("/api/auth/telegram/link")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(initDataJson(initData)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.telegramLinked").value(true))
                .andExpect(jsonPath("$.data.telegramUsername").value("link-user"));
    }

    @Test
    void authenticatedUserCanUnlinkTelegramAccount() throws Exception {
        String accessToken = register("telegram-unlink@example.com").get("accessToken").asText();
        String initData = initData(1010L, Instant.now().getEpochSecond(), "unlink-user");

        mockMvc.perform(post("/api/auth/telegram/link")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(initDataJson(initData)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.telegramLinked").value(true));

        mockMvc.perform(post("/api/auth/telegram/unlink")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.telegramLinked").value(false))
                .andExpect(jsonPath("$.data.telegramUsername").doesNotExist())
                .andExpect(jsonPath("$.data.telegramFirstName").doesNotExist())
                .andExpect(jsonPath("$.data.telegramLastName").doesNotExist())
                .andExpect(jsonPath("$.data.telegramLinkedAt").doesNotExist());
        assertThat(userRepository.findByEmailIgnoreCase("telegram-unlink@example.com").orElseThrow().getTelegramChatId())
                .isNull();

        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.telegramLinked").value(false));
    }

    @Test
    void unlinkEndpointRequiresJwt() throws Exception {
        mockMvc.perform(post("/api/auth/telegram/unlink"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void unlinkDoesNotAffectOtherUsers() throws Exception {
        String firstAccessToken = register("telegram-keep@example.com").get("accessToken").asText();
        String secondAccessToken = register("telegram-unlink-other@example.com").get("accessToken").asText();
        String firstInitData = initData(1011L, Instant.now().getEpochSecond(), "keep-user");
        String secondInitData = initData(1012L, Instant.now().getEpochSecond(), "unlink-other-user");

        mockMvc.perform(post("/api/auth/telegram/link")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + firstAccessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(initDataJson(firstInitData)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/telegram/link")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + secondAccessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(initDataJson(secondInitData)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/telegram/unlink")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + secondAccessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.telegramLinked").value(false));

        mockMvc.perform(get("/api/auth/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + firstAccessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.telegramLinked").value(true))
                .andExpect(jsonPath("$.data.telegramUsername").value("keep-user"));
    }

    @Test
    void cannotLinkTelegramAccountAlreadyLinkedToAnotherUser() throws Exception {
        String firstAccessToken = register("telegram-owner@example.com").get("accessToken").asText();
        String secondAccessToken = register("telegram-other@example.com").get("accessToken").asText();
        String initData = initData(1007L, Instant.now().getEpochSecond(), "already-linked");

        mockMvc.perform(post("/api/auth/telegram/link")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + firstAccessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(initDataJson(initData)))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/telegram/link")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + secondAccessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(initDataJson(initData)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("TELEGRAM_ACCOUNT_ALREADY_LINKED"));
    }

    @Test
    void authenticatedUserCanConsumeOwnTelegramInvite() throws Exception {
        JsonNode registered = register("telegram-invite-owner@example.com");
        String accessToken = registered.get("accessToken").asText();
        User user = userRepository.findByEmailIgnoreCase("telegram-invite-owner@example.com").orElseThrow();
        user.prepareTelegramInvite("invite-token-123", Instant.now(), Instant.now().plusSeconds(3600));
        userRepository.save(user);

        mockMvc.perform(post("/api/auth/telegram/link-invite")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(inviteLinkJson(initData(1013L, Instant.now().getEpochSecond(), "invite-user"), "invite-token-123")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.telegramLinked").value(true))
                .andExpect(jsonPath("$.data.telegramUsername").value("invite-user"));

        User linked = userRepository.findByEmailIgnoreCase("telegram-invite-owner@example.com").orElseThrow();
        assertThat(linked.getTelegramUserId()).isEqualTo(1013L);
        assertThat(linked.getTelegramChatId()).isEqualTo(1013L);
        assertThat(linked.getTelegramInviteToken()).isNull();
    }

    @Test
    void wrongCrmUserCannotConsumeTelegramInvite() throws Exception {
        String firstAccessToken = register("telegram-invite-first@example.com").get("accessToken").asText();
        String secondAccessToken = register("telegram-invite-second@example.com").get("accessToken").asText();
        User firstUser = userRepository.findByEmailIgnoreCase("telegram-invite-first@example.com").orElseThrow();
        firstUser.prepareTelegramInvite("invite-token-wrong-user", Instant.now(), Instant.now().plusSeconds(3600));
        userRepository.save(firstUser);

        mockMvc.perform(post("/api/auth/telegram/link-invite")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + secondAccessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(inviteLinkJson(initData(1014L, Instant.now().getEpochSecond(), "wrong-user"), "invite-token-wrong-user")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        assertThat(firstAccessToken).isNotBlank();
    }

    @Test
    void inviteCannotLinkTelegramAccountAlreadyLinkedToAnotherUser() throws Exception {
        String firstAccessToken = register("telegram-invite-linked-first@example.com").get("accessToken").asText();
        String secondAccessToken = register("telegram-invite-linked-second@example.com").get("accessToken").asText();
        String initData = initData(1015L, Instant.now().getEpochSecond(), "invite-already-linked");

        mockMvc.perform(post("/api/auth/telegram/link")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + firstAccessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(initDataJson(initData)))
                .andExpect(status().isOk());

        User secondUser = userRepository.findByEmailIgnoreCase("telegram-invite-linked-second@example.com").orElseThrow();
        secondUser.prepareTelegramInvite("invite-token-already-linked", Instant.now(), Instant.now().plusSeconds(3600));
        userRepository.save(secondUser);

        mockMvc.perform(post("/api/auth/telegram/link-invite")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + secondAccessToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(inviteLinkJson(initData, "invite-token-already-linked")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TELEGRAM_ACCOUNT_ALREADY_LINKED"));
    }

    @Test
    void emailPasswordLoginStillWorks() throws Exception {
        register("telegram-normal-login@example.com");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "telegram-normal-login@example.com",
                                  "password": "StrongPassword123"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString(REFRESH_COOKIE_NAME + "=")))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty());
    }

    private JsonNode register(String email) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "companyName": "FixPro Service",
                                  "fullName": "Jane Owner",
                                  "email": "%s",
                                  "password": "StrongPassword123"
                                }
                                """.formatted(email)))
                .andExpect(status().isOk())
                .andReturn();

        Cookie cookie = refreshCookie(result);
        assertThat(cookie.getValue()).isNotBlank();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("data");
    }

    private Cookie refreshCookie(MvcResult result) {
        String setCookie = result.getResponse().getHeader(HttpHeaders.SET_COOKIE);
        assertThat(setCookie).isNotBlank();
        assertThat(setCookie).contains(REFRESH_COOKIE_NAME + "=");
        String value = setCookie.substring((REFRESH_COOKIE_NAME + "=").length());
        int end = value.indexOf(';');
        if (end >= 0) {
            value = value.substring(0, end);
        }
        return new Cookie(REFRESH_COOKIE_NAME, value);
    }

    private String initData(long telegramUserId, long authDate, String username) throws Exception {
        String userJson = objectMapper.writeValueAsString(Map.of(
                "id", telegramUserId,
                "first_name", "John",
                "last_name", "Smith",
                "username", username,
                "photo_url", "https://example.test/avatar.jpg"
        ));

        TreeMap<String, String> data = new TreeMap<>();
        data.put("auth_date", String.valueOf(authDate));
        data.put("query_id", "AAHdF6IQAAAAAN0XohDhrOrc");
        data.put("user", userJson);

        String dataCheckString = data.entrySet()
                .stream()
                .map(entry -> entry.getKey() + "=" + entry.getValue())
                .collect(Collectors.joining("\n"));
        String hash = HexFormat.of().formatHex(hmac(hmac("WebAppData".getBytes(StandardCharsets.UTF_8), BOT_TOKEN), dataCheckString));

        return data.entrySet()
                .stream()
                .map(entry -> encode(entry.getKey()) + "=" + encode(entry.getValue()))
                .collect(Collectors.joining("&")) + "&hash=" + hash;
    }

    private byte[] hmac(byte[] key, String data) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
    }

    private byte[] sha256(String data) throws Exception {
        return java.security.MessageDigest.getInstance("SHA-256").digest(data.getBytes(StandardCharsets.UTF_8));
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private String initDataJson(String initData) throws Exception {
        return objectMapper.writeValueAsString(Map.of("initData", initData));
    }

    private String inviteLinkJson(String initData, String inviteToken) throws Exception {
        return objectMapper.writeValueAsString(Map.of(
                "initData", initData,
                "inviteToken", inviteToken
        ));
    }

    private Map<String, String> telegramWidgetPayload(long telegramUserId, long authDate, String username) throws Exception {
        TreeMap<String, String> data = new TreeMap<>();
        data.put("auth_date", String.valueOf(authDate));
        data.put("first_name", "John");
        data.put("id", String.valueOf(telegramUserId));
        data.put("last_name", "Smith");
        data.put("photo_url", "https://example.test/avatar.jpg");
        data.put("username", username);

        String dataCheckString = data.entrySet()
                .stream()
                .map(entry -> entry.getKey() + "=" + entry.getValue())
                .collect(Collectors.joining("\n"));
        data.put("hash", HexFormat.of().formatHex(hmac(sha256(BOT_TOKEN), dataCheckString)));
        return data;
    }

    private String telegramWidgetJson(Map<String, String> payload) throws Exception {
        return objectMapper.writeValueAsString(payload);
    }
}
