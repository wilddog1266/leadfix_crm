package com.leadfix.user.service;

import com.leadfix.user.dto.UserProfileResponse;
import com.leadfix.user.entity.User;
import org.springframework.stereotype.Component;

@Component
public class UserProfileMapper {

    public UserProfileResponse toResponse(User user) {
        return new UserProfileResponse(
                user.getId(),
                user.getCompany().getId(),
                user.getCompany().getName(),
                user.getEmail(),
                user.getFullName(),
                user.getRole(),
                user.isEnabled(),
                user.getCreatedAt(),
                user.getTelegramUserId() != null,
                user.getTelegramUsername(),
                user.getTelegramFirstName(),
                user.getTelegramLastName(),
                user.getTelegramLinkedAt()
        );
    }
}
