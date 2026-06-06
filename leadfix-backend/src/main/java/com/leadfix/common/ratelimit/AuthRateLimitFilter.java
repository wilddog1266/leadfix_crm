package com.leadfix.common.ratelimit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.leadfix.common.response.ApiErrorResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class AuthRateLimitFilter extends OncePerRequestFilter {

    private static final String ERROR_CODE = "RATE_LIMIT_EXCEEDED";
    private static final String ERROR_MESSAGE = "Too many requests. Please try again later.";
    private static final String HEADER_LIMIT = "X-RateLimit-Limit";
    private static final String HEADER_REMAINING = "X-RateLimit-Remaining";
    private static final String HEADER_RESET = "X-RateLimit-Reset";

    private final RateLimitProperties properties;
    private final InMemoryRateLimiter rateLimiter;
    private final ObjectMapper objectMapper;

    public AuthRateLimitFilter(RateLimitProperties properties, InMemoryRateLimiter rateLimiter, ObjectMapper objectMapper) {
        this.properties = properties;
        this.rateLimiter = rateLimiter;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        Optional<RateLimitRule> rule = ruleFor(request);
        if (rule.isEmpty()) {
            filterChain.doFilter(request, response);
            return;
        }

        String key = rule.get().name() + ":" + clientIp(request);
        RateLimitResult result = rateLimiter.consume(key, rule.get());
        addRateLimitHeaders(response, result);

        if (result.allowed()) {
            filterChain.doFilter(request, response);
            return;
        }

        response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(Math.max(1L, result.resetEpochSeconds() - java.time.Instant.now().getEpochSecond())));
        ApiErrorResponse body = ApiErrorResponse.of(ERROR_CODE, ERROR_MESSAGE, request.getRequestURI());
        objectMapper.writeValue(response.getWriter(), body);
    }

    private Optional<RateLimitRule> ruleFor(HttpServletRequest request) {
        if (!properties.isEnabled() || !HttpMethod.POST.matches(request.getMethod())) {
            return Optional.empty();
        }

        String path = request.getRequestURI();
        if ("/api/auth/login".equals(path) || "/api/auth/telegram".equals(path) || "/api/auth/telegram/widget".equals(path)) {
            return Optional.of(new RateLimitRule("auth-login", properties.getLoginCapacity(), Duration.ofMinutes(properties.getLoginRefillMinutes())));
        }
        if ("/api/auth/register".equals(path)) {
            return Optional.of(new RateLimitRule("auth-register", properties.getRegisterCapacity(), Duration.ofMinutes(properties.getRegisterRefillMinutes())));
        }
        if ("/api/auth/refresh".equals(path)) {
            return Optional.of(new RateLimitRule("auth-refresh", properties.getRefreshCapacity(), Duration.ofMinutes(properties.getRefreshRefillMinutes())));
        }
        return Optional.empty();
    }

    private void addRateLimitHeaders(HttpServletResponse response, RateLimitResult result) {
        response.setHeader(HEADER_LIMIT, String.valueOf(result.limit()));
        response.setHeader(HEADER_REMAINING, String.valueOf(result.remaining()));
        response.setHeader(HEADER_RESET, String.valueOf(result.resetEpochSeconds()));
    }

    private String clientIp(HttpServletRequest request) {
        // Production proxy headers should only be trusted after configuring a trusted proxy boundary.
        return request.getRemoteAddr() == null ? "unknown" : request.getRemoteAddr();
    }
}
