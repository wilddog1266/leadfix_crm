package com.leadfix.common.security;

public record CurrentUser(
        Long userId,
        Long companyId,
        String email,
        String role
) {
}
