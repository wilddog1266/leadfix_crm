package com.leadfix.telegram.service;

import com.leadfix.common.exception.ApiException;
import org.springframework.http.HttpStatus;

public class InvalidTelegramAuthException extends ApiException {

    public InvalidTelegramAuthException() {
        super(HttpStatus.UNAUTHORIZED, "INVALID_TELEGRAM_AUTH", "Invalid Telegram authentication");
    }
}
