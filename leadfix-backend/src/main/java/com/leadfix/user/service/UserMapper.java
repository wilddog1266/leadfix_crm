package com.leadfix.user.service;

import com.leadfix.telegram.service.TelegramMiniAppLinkService;
import com.leadfix.user.dto.UserResponse;
import com.leadfix.user.entity.User;
import java.time.Instant;
import org.springframework.stereotype.Component;

@Component
public class UserMapper {

    private final TelegramMiniAppLinkService telegramMiniAppLinkService;

    public UserMapper(TelegramMiniAppLinkService telegramMiniAppLinkService) {
        this.telegramMiniAppLinkService = telegramMiniAppLinkService;
    }

    public UserResponse toResponse(User user) {
        return toResponse(user, false);
    }

    public UserResponse toResponse(User user, boolean includeInviteLink) {
        boolean invitePending = user.hasPendingTelegramInvite(Instant.now());
        return new UserResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole(),
                user.isEnabled(),
                user.getTelegramUserId() != null,
                user.getTelegramUsername(),
                user.getTelegramFirstName(),
                user.getTelegramLastName(),
                user.getTelegramLinkedAt(),
                invitePending,
                invitePending && includeInviteLink
                        ? telegramMiniAppLinkService.telegramInviteUrl(user.getTelegramInviteToken()).orElse(null)
                        : null,
                invitePending ? user.getTelegramInviteCreatedAt() : null,
                invitePending ? user.getTelegramInviteExpiresAt() : null,
                user.getCreatedAt(),
                user.getUpdatedAt()
        );
    }
}
