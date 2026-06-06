package com.leadfix.client.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ClientRequest(
        @NotBlank @Size(min = 2, max = 120) String fullName,
        @NotBlank @Size(min = 5, max = 30) String phone,
        @Email String email,
        @Size(max = 80) String source,
        @Size(max = 2000) String notes
) {
}
