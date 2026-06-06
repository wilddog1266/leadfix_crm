package com.leadfix.user.dto;

import jakarta.validation.constraints.NotNull;

public record UserEnabledUpdateRequest(
        @NotNull Boolean enabled
) {
}
