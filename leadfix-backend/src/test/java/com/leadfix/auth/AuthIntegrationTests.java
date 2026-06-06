package com.leadfix.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:leadfixauth;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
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
        "leadfix.cors.allowed-origins=http://localhost:5173",
        "app.auth.refresh-cookie-name=leadfix_refresh_token",
        "app.auth.refresh-cookie-path=/api/auth",
        "app.auth.refresh-cookie-secure=false",
        "app.auth.refresh-cookie-http-only=true",
        "app.auth.refresh-cookie-same-site=Lax"
})
@AutoConfigureMockMvc
class AuthIntegrationTests {

    private static final String REFRESH_COOKIE_NAME = "leadfix_refresh_token";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void registerSuccessSetsRefreshCookie() throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson("FixPro Service", "Jane Owner", "register-success@example.com", "StrongPassword123")))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString(REFRESH_COOKIE_NAME + "=")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("HttpOnly")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("SameSite=Lax")))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").doesNotExist())
                .andExpect(jsonPath("$.data.user.companyName").value("FixPro Service"))
                .andExpect(jsonPath("$.data.user.role").value("OWNER"))
                .andReturn();

        assertThat(refreshCookie(result).getValue()).isNotBlank();
    }

    @Test
    void loginSuccessSetsRefreshCookie() throws Exception {
        register("login-success@example.com", "StrongPassword123");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "login-success@example.com",
                                  "password": "StrongPassword123"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString(REFRESH_COOKIE_NAME + "=")))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").doesNotExist());
    }

    @Test
    void refreshReadsCookieAndRotatesRefreshCookie() throws Exception {
        Cookie refreshCookie = register("refresh-rotate@example.com", "StrongPassword123").refreshCookie();

        MvcResult result = refresh(refreshCookie)
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString(REFRESH_COOKIE_NAME + "=")))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").doesNotExist())
                .andReturn();

        Cookie rotatedCookie = refreshCookie(result);
        assertThat(rotatedCookie.getValue()).isNotEqualTo(refreshCookie.getValue());
    }

    @Test
    void oldRefreshCookieCannotBeUsedAgain() throws Exception {
        Cookie refreshCookie = register("refresh-old-rejected@example.com", "StrongPassword123").refreshCookie();
        refresh(refreshCookie).andExpect(status().isOk());

        refresh(refreshCookie)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void reusingOldRefreshCookieRevokesFamily() throws Exception {
        Cookie firstRefreshCookie = register("refresh-family-revoke@example.com", "StrongPassword123").refreshCookie();
        Cookie secondRefreshCookie = refreshCookie(refresh(firstRefreshCookie)
                .andExpect(status().isOk())
                .andReturn());

        refresh(firstRefreshCookie).andExpect(status().isUnauthorized());

        refresh(secondRefreshCookie)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void logoutClearsCookieAndRevokesProvidedRefreshToken() throws Exception {
        Cookie refreshCookie = register("logout-refresh@example.com", "StrongPassword123").refreshCookie();

        logout(refreshCookie)
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString(REFRESH_COOKIE_NAME + "=")));

        refresh(refreshCookie)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void expiredRefreshCookieIsRejected() throws Exception {
        Cookie refreshCookie = register("refresh-expired@example.com", "StrongPassword123").refreshCookie();
        jdbcTemplate.update(
                "update refresh_tokens set expires_at = ? where token_hash = ?",
                Instant.now().minusSeconds(60),
                sha256(refreshCookie.getValue())
        );

        refresh(refreshCookie)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void refreshWithoutCookieReturnsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/auth/refresh"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void logoutWithoutCookieStillClearsCookie() throws Exception {
        mockMvc.perform(post("/api/auth/logout"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")));
    }

    @Test
    void corsAllowsCredentialsForConfiguredFrontendOrigin() throws Exception {
        mockMvc.perform(options("/api/auth/login")
                        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"))
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true"));
    }

    @Test
    void duplicateEmailReturnsConflict() throws Exception {
        register("duplicate@example.com", "StrongPassword123");

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson("Other Service", "Other Owner", "DUPLICATE@example.com", "StrongPassword123")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("CONFLICT"));
    }

    @Test
    void invalidLoginReturnsJsonError() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "missing@example.com",
                                  "password": "wrong-password"
                                }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void meWorksWithBearerAccessToken() throws Exception {
        String accessToken = register("me@example.com", "StrongPassword123").data().get("accessToken").asText();

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.email").value("me@example.com"))
                .andExpect(jsonPath("$.data.companyId").isNumber());
    }

    @Test
    void protectedApiRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    private AuthTestResult register(String email, String password) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(registerJson("FixPro Service", "Jane Owner", email, password)))
                .andExpect(status().isOk())
                .andReturn();

        JsonNode data = objectMapper.readTree(result.getResponse().getContentAsString()).get("data");
        return new AuthTestResult(data, refreshCookie(result));
    }

    private ResultActions refresh(Cookie refreshCookie) throws Exception {
        return mockMvc.perform(post("/api/auth/refresh")
                .cookie(refreshCookie));
    }

    private ResultActions logout(Cookie refreshCookie) throws Exception {
        return mockMvc.perform(post("/api/auth/logout")
                .cookie(refreshCookie));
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

    private String sha256(String rawToken) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        return HexFormat.of().formatHex(digest.digest(rawToken.getBytes(StandardCharsets.UTF_8)));
    }

    private String registerJson(String companyName, String fullName, String email, String password) {
        return """
                {
                  "companyName": "%s",
                  "fullName": "%s",
                  "email": "%s",
                  "password": "%s"
                }
                """.formatted(companyName, fullName, email, password);
    }

    private record AuthTestResult(JsonNode data, Cookie refreshCookie) {
    }
}
