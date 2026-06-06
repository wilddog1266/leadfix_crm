package com.leadfix.auth.service;

import com.leadfix.auth.config.AuthCookieProperties;
import com.leadfix.common.security.JwtProperties;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Service;

@Service
public class RefreshCookieService {

    private final AuthCookieProperties cookieProperties;
    private final JwtProperties jwtProperties;

    public RefreshCookieService(AuthCookieProperties cookieProperties, JwtProperties jwtProperties) {
        this.cookieProperties = cookieProperties;
        this.jwtProperties = jwtProperties;
    }

    public Optional<String> readRefreshToken(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null || cookies.length == 0) {
            return Optional.empty();
        }

        return Arrays.stream(cookies)
                .filter(cookie -> cookieProperties.getRefreshCookieName().equals(cookie.getName()))
                .map(Cookie::getValue)
                .filter(value -> value != null && !value.isBlank())
                .findFirst();
    }

    public void addRefreshCookie(HttpServletResponse response, String refreshToken) {
        response.addHeader(HttpHeaders.SET_COOKIE, buildCookie(refreshToken, maxAge()).toString());
    }

    public void clearRefreshCookie(HttpServletResponse response) {
        response.addHeader(HttpHeaders.SET_COOKIE, buildCookie("", Duration.ZERO).toString());
    }

    private ResponseCookie buildCookie(String value, Duration maxAge) {
        return ResponseCookie.from(cookieProperties.getRefreshCookieName(), value)
                .httpOnly(cookieProperties.isRefreshCookieHttpOnly())
                .secure(cookieProperties.isRefreshCookieSecure())
                .sameSite(cookieProperties.getRefreshCookieSameSite())
                .path(cookieProperties.getRefreshCookiePath())
                .maxAge(maxAge)
                .build();
    }

    private Duration maxAge() {
        Integer configuredDays = cookieProperties.getRefreshCookieMaxAgeDays();
        long days = configuredDays == null ? jwtProperties.getRefreshTokenTtlDays() : configuredDays;
        return Duration.ofDays(days);
    }
}
