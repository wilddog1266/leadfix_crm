package com.leadfix.user.dto;

import com.leadfix.user.entity.UserRole;

public record AssigneeResponse(
        Long id,
        String fullName,
        String email,
        UserRole role,
        boolean telegramLinked
) {
}
