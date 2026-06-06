package com.leadfix.auth.controller;

import com.leadfix.auth.dto.AccessTokenResponse;
import com.leadfix.auth.dto.AuthResponse;
import com.leadfix.auth.dto.LoginRequest;
import com.leadfix.auth.dto.RegisterRequest;
import com.leadfix.auth.dto.TelegramAuthRequest;
import com.leadfix.auth.dto.TelegramInviteLinkRequest;
import com.leadfix.auth.dto.TelegramWidgetAuthRequest;
import com.leadfix.auth.service.AuthSession;
import com.leadfix.auth.service.AuthService;
import com.leadfix.auth.service.RefreshCookieService;
import com.leadfix.common.exception.UnauthorizedException;
import com.leadfix.common.response.ApiResponse;
import com.leadfix.common.security.SecurityUtils;
import com.leadfix.user.dto.UserProfileResponse;
import com.leadfix.user.service.UserService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final UserService userService;
    private final RefreshCookieService refreshCookieService;

    public AuthController(AuthService authService, UserService userService, RefreshCookieService refreshCookieService) {
        this.authService = authService;
        this.userService = userService;
        this.refreshCookieService = refreshCookieService;
    }

    @PostMapping("/register")
    public ApiResponse<AuthResponse> register(@Valid @RequestBody RegisterRequest request, HttpServletResponse response) {
        AuthSession session = authService.register(request);
        refreshCookieService.addRefreshCookie(response, session.refreshToken());
        return ApiResponse.ok(session.authResponse(), "Registration successful");
    }

    @PostMapping("/login")
    public ApiResponse<AuthResponse> login(@Valid @RequestBody LoginRequest request, HttpServletResponse response) {
        AuthSession session = authService.login(request);
        refreshCookieService.addRefreshCookie(response, session.refreshToken());
        return ApiResponse.ok(session.authResponse(), "Login successful");
    }

    @PostMapping("/telegram")
    public ApiResponse<AuthResponse> telegramLogin(@Valid @RequestBody TelegramAuthRequest request, HttpServletResponse response) {
        AuthSession session = authService.loginWithTelegram(request);
        refreshCookieService.addRefreshCookie(response, session.refreshToken());
        return ApiResponse.ok(session.authResponse(), "Telegram login successful");
    }

    @PostMapping("/telegram/widget")
    public ApiResponse<AuthResponse> telegramWidgetLogin(@Valid @RequestBody TelegramWidgetAuthRequest request, HttpServletResponse response) {
        AuthSession session = authService.loginWithTelegramWidget(request);
        refreshCookieService.addRefreshCookie(response, session.refreshToken());
        return ApiResponse.ok(session.authResponse(), "Telegram login successful");
    }

    @PostMapping("/telegram/link")
    public ApiResponse<UserProfileResponse> linkTelegram(@Valid @RequestBody TelegramAuthRequest request) {
        return ApiResponse.ok(authService.linkTelegram(SecurityUtils.currentUser(), request), "Telegram account linked");
    }

    @PostMapping("/telegram/link-invite")
    public ApiResponse<UserProfileResponse> linkTelegramInvite(@Valid @RequestBody TelegramInviteLinkRequest request) {
        return ApiResponse.ok(authService.linkTelegramInvite(SecurityUtils.currentUser(), request), "Telegram account linked");
    }

    @PostMapping("/telegram/unlink")
    public ApiResponse<UserProfileResponse> unlinkTelegram() {
        return ApiResponse.ok(authService.unlinkTelegram(SecurityUtils.currentUser()), "Telegram account unlinked");
    }

    @PostMapping("/refresh")
    public ApiResponse<AccessTokenResponse> refresh(HttpServletRequest request, HttpServletResponse response) {
        String refreshToken = refreshCookieService.readRefreshToken(request)
                .orElseThrow(() -> new UnauthorizedException("Invalid refresh token"));
        AuthSession session = authService.refresh(refreshToken);
        refreshCookieService.addRefreshCookie(response, session.refreshToken());
        return ApiResponse.ok(session.accessTokenResponse(), "Access token refreshed");
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(HttpServletRequest request, HttpServletResponse response) {
        refreshCookieService.readRefreshToken(request).ifPresent(authService::logout);
        refreshCookieService.clearRefreshCookie(response);
        return ApiResponse.ok(null, "Logout successful");
    }

    @GetMapping("/me")
    public ApiResponse<UserProfileResponse> me() {
        return ApiResponse.ok(userService.getCurrentProfile(SecurityUtils.currentUser()));
    }
}
