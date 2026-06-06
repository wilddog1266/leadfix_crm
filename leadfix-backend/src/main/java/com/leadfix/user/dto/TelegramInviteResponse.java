package com.leadfix.user.dto;

import java.time.Instant;

public record TelegramInviteResponse(
        Long userId,
        String inviteLink,
        Instant inviteCreatedAt,
        Instant inviteExpiresAt
) {
}
