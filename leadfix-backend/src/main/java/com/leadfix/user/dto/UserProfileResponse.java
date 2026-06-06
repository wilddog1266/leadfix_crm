package com.leadfix.user.dto;

import com.leadfix.user.entity.UserRole;
import java.time.Instant;

public record UserProfileResponse(
        Long id,
        Long companyId,
        String companyName,
        String email,
        String fullName,
        UserRole role,
        boolean enabled,
        Instant createdAt,
        boolean telegramLinked,
        String telegramUsername,
        String telegramFirstName,
        String telegramLastName,
        Instant telegramLinkedAt
) {
}
