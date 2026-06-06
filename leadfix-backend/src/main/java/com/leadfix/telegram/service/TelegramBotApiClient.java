package com.leadfix.telegram.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.leadfix.telegram.config.TelegramProperties;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

@Service
public class TelegramBotApiClient implements TelegramClient {

    private final TelegramProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public TelegramBotApiClient(TelegramProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(Math.max(1, properties.getTimeoutSeconds())))
                .build();
    }

    @Override
    public void sendMessage(String message, List<TelegramInlineButton> buttons) {
        if (!properties.hasRequiredSettings()) {
            throw new TelegramNotificationException("Telegram bot token or chat id is not configured");
        }
        sendMessage(properties.getChatId(), message, buttons);
    }

    @Override
    public void sendMessage(String chatId, String message, List<TelegramInlineButton> buttons) {
        if (!properties.hasAuthSettings()) {
            throw new TelegramNotificationException("Telegram bot token is not configured");
        }
        if (chatId == null || chatId.isBlank()) {
            throw new TelegramNotificationException("Telegram chat id is not configured");
        }
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://api.telegram.org/bot" + properties.getBotToken() + "/sendMessage"))
                .timeout(Duration.ofSeconds(Math.max(1, properties.getTimeoutSeconds())))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(buildPayload(chatId, message, buttons)))
                .build();

        try {
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new TelegramNotificationException("Telegram API returned HTTP " + response.statusCode());
            }
        } catch (IOException ex) {
            throw new TelegramNotificationException("Telegram API request failed", ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new TelegramNotificationException("Telegram API request interrupted", ex);
        }
    }

    String buildPayload(String message, List<TelegramInlineButton> buttons) {
        return buildPayload(properties.getChatId(), message, buttons);
    }

    String buildPayload(String chatId, String message, List<TelegramInlineButton> buttons) {
        try {
            Map<String, Object> body = new java.util.LinkedHashMap<>();
            body.put("chat_id", chatId);
            body.put("text", message);
            body.put("disable_web_page_preview", true);

            List<TelegramInlineButton> safeButtons = buttons == null ? List.of() : buttons;
            if (!safeButtons.isEmpty()) {
                List<List<Map<String, String>>> keyboard = new ArrayList<>();
                for (TelegramInlineButton button : safeButtons) {
                    keyboard.add(List.of(Map.of(
                            "text", button.text(),
                            "url", button.url()
                    )));
                }
                body.put("reply_markup", Map.of("inline_keyboard", keyboard));
            }

            return objectMapper.writeValueAsString(body);
        } catch (JsonProcessingException ex) {
            throw new TelegramNotificationException("Telegram message serialization failed", ex);
        }
    }
}
