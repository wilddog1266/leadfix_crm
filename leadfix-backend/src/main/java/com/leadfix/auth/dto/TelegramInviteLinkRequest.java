package com.leadfix.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record TelegramInviteLinkRequest(
        @NotBlank String initData,
        @NotBlank String inviteToken
) {
}
