package com.leadfix.auth.service;

import com.leadfix.auth.dto.AccessTokenResponse;
import com.leadfix.auth.dto.AuthResponse;

public record AuthSession(
        AuthResponse authResponse,
        AccessTokenResponse accessTokenResponse,
        String refreshToken
) {

    public static AuthSession authenticated(AuthResponse response, String refreshToken) {
        return new AuthSession(response, null, refreshToken);
    }

    public static AuthSession refreshed(AccessTokenResponse response, String refreshToken) {
        return new AuthSession(null, response, refreshToken);
    }
}
