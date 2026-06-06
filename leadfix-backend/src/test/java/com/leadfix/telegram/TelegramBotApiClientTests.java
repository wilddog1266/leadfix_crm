package com.leadfix.telegram.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.leadfix.telegram.config.TelegramProperties;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class TelegramBotApiClientTests {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void includesReplyMarkupWhenButtonsArePresent() throws Exception {
        TelegramBotApiClient client = new TelegramBotApiClient(properties(), objectMapper);

        String payload = client.buildPayload("Reminder text", List.of(
                new TelegramInlineButton("Open Lead", "https://t.me/test_leadfix_bot/app?startapp=lead_456"),
                new TelegramInlineButton("Open Repair Status", "https://t.me/test_leadfix_bot/app?startapp=repair_test-token")
        ));

        JsonNode root = objectMapper.readTree(payload);
        assertThat(root.path("chat_id").asText()).isEqualTo("test-chat");
        assertThat(root.path("text").asText()).isEqualTo("Reminder text");
        assertThat(root.path("reply_markup").path("inline_keyboard")).hasSize(2);
        assertThat(root.path("reply_markup").path("inline_keyboard").get(0).get(0).path("text").asText())
                .isEqualTo("Open Lead");
        assertThat(root.path("reply_markup").path("inline_keyboard").get(1).get(0).path("url").asText())
                .isEqualTo("https://t.me/test_leadfix_bot/app?startapp=repair_test-token");
    }

    @Test
    void omitsReplyMarkupWhenButtonsAreEmpty() throws Exception {
        TelegramBotApiClient client = new TelegramBotApiClient(properties(), objectMapper);

        String payload = client.buildPayload("Reminder text", List.of());

        JsonNode root = objectMapper.readTree(payload);
        assertThat(root.has("reply_markup")).isFalse();
    }

    private TelegramProperties properties() {
        TelegramProperties properties = new TelegramProperties();
        properties.setBotToken("test-token");
        properties.setChatId("test-chat");
        properties.setTimeoutSeconds(5);
        return properties;
    }
}
