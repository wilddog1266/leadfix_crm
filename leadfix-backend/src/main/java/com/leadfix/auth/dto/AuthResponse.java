package com.leadfix.auth.dto;

import com.leadfix.user.dto.UserProfileResponse;

public record AuthResponse(
        String accessToken,
        String tokenType,
        long expiresInSeconds,
        UserProfileResponse user
) {
}
