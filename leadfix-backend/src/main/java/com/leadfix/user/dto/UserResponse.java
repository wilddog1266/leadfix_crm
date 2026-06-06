package com.leadfix.user.dto;

import com.leadfix.user.entity.UserRole;
import java.time.Instant;

public record UserResponse(
        Long id,
        String fullName,
        String email,
        UserRole role,
        boolean enabled,
        boolean telegramLinked,
        String telegramUsername,
        String telegramFirstName,
        String telegramLastName,
        Instant telegramLinkedAt,
        boolean telegramInvitePending,
        String telegramInviteLink,
        Instant telegramInviteCreatedAt,
        Instant telegramInviteExpiresAt,
        Instant createdAt,
        Instant updatedAt
) {
}
