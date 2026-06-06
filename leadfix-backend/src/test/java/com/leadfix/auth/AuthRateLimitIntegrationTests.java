package com.leadfix.auth;

import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:leadfixratelimit;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "leadfix.jwt.secret=test-secret-with-at-least-32-characters",
        "leadfix.jwt.issuer=leadfix-test",
        "leadfix.jwt.access-token-ttl-minutes=20",
        "leadfix.jwt.refresh-token-ttl-days=14",
        "app.auth.refresh-cookie-name=leadfix_refresh_token",
        "app.auth.refresh-cookie-path=/api/auth",
        "app.auth.refresh-cookie-secure=false",
        "app.auth.refresh-cookie-http-only=true",
        "app.auth.refresh-cookie-same-site=Lax",
        "app.rate-limit.enabled=true",
        "app.rate-limit.login-capacity=1",
        "app.rate-limit.login-refill-minutes=1",
        "app.rate-limit.register-capacity=1",
        "app.rate-limit.register-refill-minutes=1",
        "app.rate-limit.refresh-capacity=1",
        "app.rate-limit.refresh-refill-minutes=1"
})
@AutoConfigureMockMvc
class AuthRateLimitIntegrationTests {

    private static final String REFRESH_COOKIE_NAME = "leadfix_refresh_token";

    @Autowired
    private MockMvc mockMvc;

    @Test
    void normalLoginWorksUnderLimit() throws Exception {
        register("10.0.0.1", "normal-login@example.com");

        mockMvc.perform(withRemoteAddress(loginRequest("normal-login@example.com", "StrongPassword123"), "10.0.0.2"))
                .andExpect(status().isOk())
                .andExpect(header().string("X-RateLimit-Limit", "1"))
                .andExpect(header().string("X-RateLimit-Remaining", "0"))
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void loginReturnsTooManyRequestsAfterLimitExceeded() throws Exception {
        register("10.0.0.3", "limited-login@example.com");
        mockMvc.perform(withRemoteAddress(loginRequest("limited-login@example.com", "StrongPassword123"), "10.0.0.4"))
                .andExpect(status().isOk());

        mockMvc.perform(withRemoteAddress(loginRequest("limited-login@example.com", "StrongPassword123"), "10.0.0.4"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("X-RateLimit-Limit", "1"))
                .andExpect(header().string("X-RateLimit-Remaining", "0"))
                .andExpect(header().exists("X-RateLimit-Reset"))
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("RATE_LIMIT_EXCEEDED"))
                .andExpect(jsonPath("$.message").value("Too many requests. Please try again later."))
                .andExpect(jsonPath("$.path").value("/api/auth/login"));
    }

    @Test
    void registerReturnsTooManyRequestsAfterLimitExceeded() throws Exception {
        register("10.0.0.5", "limited-register-one@example.com");

        mockMvc.perform(withRemoteAddress(registerRequest("limited-register-two@example.com"), "10.0.0.5"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("RATE_LIMIT_EXCEEDED"))
                .andExpect(jsonPath("$.message").value("Too many requests. Please try again later."))
                .andExpect(jsonPath("$.path").value("/api/auth/register"));
    }

    @Test
    void refreshReturnsTooManyRequestsAfterLimitExceeded() throws Exception {
        Cookie refreshCookie = register("10.0.0.6", "limited-refresh@example.com");

        MvcResult firstRefresh = mockMvc.perform(withRemoteAddress(post("/api/auth/refresh")
                        .cookie(refreshCookie), "10.0.0.7"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString(REFRESH_COOKIE_NAME + "=")))
                .andReturn();

        Cookie rotatedCookie = refreshCookie(firstRefresh);

        mockMvc.perform(withRemoteAddress(post("/api/auth/refresh")
                        .cookie(rotatedCookie), "10.0.0.7"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("RATE_LIMIT_EXCEEDED"))
                .andExpect(jsonPath("$.path").value("/api/auth/refresh"));
    }

    private Cookie register(String remoteAddress, String email) throws Exception {
        MvcResult result = mockMvc.perform(withRemoteAddress(registerRequest(email), remoteAddress))
                .andExpect(status().isOk())
                .andReturn();
        return refreshCookie(result);
    }

    private MockHttpServletRequestBuilder registerRequest(String email) {
        return post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "companyName": "FixPro Service",
                          "fullName": "Jane Owner",
                          "email": "%s",
                          "password": "StrongPassword123"
                        }
                        """.formatted(email));
    }

    private MockHttpServletRequestBuilder loginRequest(String email, String password) {
        return post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {
                          "email": "%s",
                          "password": "%s"
                        }
                        """.formatted(email, password));
    }

    private RequestBuilder withRemoteAddress(MockHttpServletRequestBuilder builder, String remoteAddress) {
        return builder.with(request -> {
            request.setRemoteAddr(remoteAddress);
            return request;
        });
    }

    private Cookie refreshCookie(MvcResult result) {
        String setCookie = result.getResponse().getHeader(HttpHeaders.SET_COOKIE);
        String value = setCookie.substring((REFRESH_COOKIE_NAME + "=").length());
        int end = value.indexOf(';');
        if (end >= 0) {
            value = value.substring(0, end);
        }
        return new Cookie(REFRESH_COOKIE_NAME, value);
    }
}
