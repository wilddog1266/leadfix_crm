package com.leadfix.common.response;

import java.time.Instant;
import java.util.List;

public record ApiErrorResponse(
        boolean success,
        String code,
        String message,
        String path,
        List<FieldError> errors,
        Instant timestamp
) {

    public static ApiErrorResponse of(String code, String message, String path) {
        return new ApiErrorResponse(false, code, message, path, List.of(), Instant.now());
    }

    public static ApiErrorResponse of(String code, String message, String path, List<FieldError> errors) {
        return new ApiErrorResponse(false, code, message, path, errors, Instant.now());
    }

    public record FieldError(String field, String message) {
    }
}
