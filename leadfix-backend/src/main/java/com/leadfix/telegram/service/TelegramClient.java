package com.leadfix.telegram.service;

import java.util.List;

public interface TelegramClient {

    default void sendMessage(String message) {
        sendMessage(message, List.of());
    }

    void sendMessage(String message, List<TelegramInlineButton> buttons);

    void sendMessage(String chatId, String message, List<TelegramInlineButton> buttons);
}
