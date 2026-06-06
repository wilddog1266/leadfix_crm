package com.leadfix.note.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LeadNoteRequest(
        @NotBlank @Size(min = 1, max = 2000) String content
) {
}
