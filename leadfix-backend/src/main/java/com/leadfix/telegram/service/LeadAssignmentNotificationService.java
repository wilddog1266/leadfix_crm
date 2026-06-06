package com.leadfix.telegram.service;

import com.leadfix.lead.entity.Lead;
import com.leadfix.telegram.config.TelegramProperties;
import com.leadfix.user.entity.User;
import com.leadfix.user.entity.UserRole;
import com.leadfix.user.repository.UserRepository;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class LeadAssignmentNotificationService {

    private static final Logger log = LoggerFactory.getLogger(LeadAssignmentNotificationService.class);
    private static final int DESCRIPTION_PREVIEW_LIMIT = 400;
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm 'UTC'")
            .withZone(ZoneOffset.UTC);

    private final TelegramClient telegramClient;
    private final TelegramProperties properties;
    private final TelegramMiniAppLinkService linkService;
    private final UserRepository userRepository;

    public LeadAssignmentNotificationService(
            TelegramClient telegramClient,
            TelegramProperties properties,
            TelegramMiniAppLinkService linkService,
            UserRepository userRepository
    ) {
        this.telegramClient = telegramClient;
        this.properties = properties;
        this.linkService = linkService;
        this.userRepository = userRepository;
    }

    public void notifyAssignedUser(Lead lead, User assignedUser) {
        notifyAssignedUsers(lead, assignedUser == null ? List.of() : List.of(assignedUser));
    }

    public void notifyAssignedUsers(Lead lead, List<User> assignedUsers) {
        if (!properties.isEnabled() || !properties.hasAuthSettings() || assignedUsers == null || assignedUsers.isEmpty()) {
            return;
        }

        Map<Long, User> uniqueUsers = uniqueUsers(assignedUsers);
        List<User> missingTelegram = new ArrayList<>();

        uniqueUsers.values().forEach(user -> {
            if (user.getTelegramChatId() == null) {
                missingTelegram.add(user);
                return;
            }
            sendAssignmentMessage(lead, user);
        });

        if (!missingTelegram.isEmpty()) {
            sendOwnerFallback(lead, missingTelegram);
        }
    }

    private void sendAssignmentMessage(Lead lead, User assignedUser) {
        try {
            telegramClient.sendMessage(
                    String.valueOf(assignedUser.getTelegramChatId()),
                    formatMessage(lead, assignedUser),
                    actionButtons(lead)
            );
        } catch (RuntimeException ex) {
            log.warn("Telegram lead assignment notification failed for lead {}", lead.getId());
        }
    }

    private void sendOwnerFallback(Lead lead, List<User> missingTelegram) {
        String chatId = userRepository.findFirstByCompanyIdAndRoleAndTelegramChatIdIsNotNullOrderByCreatedAtAsc(
                        lead.getCompany().getId(),
                        UserRole.OWNER
                )
                .map(owner -> String.valueOf(owner.getTelegramChatId()))
                .orElseGet(() -> properties.getChatId() == null || properties.getChatId().isBlank() ? null : properties.getChatId());

        if (chatId == null) {
            log.warn("Telegram lead assignment fallback unavailable for lead {}", lead.getId());
            return;
        }

        try {
            telegramClient.sendMessage(chatId, formatMissingTelegramMessage(lead, missingTelegram), actionButtons(lead));
        } catch (RuntimeException ex) {
            log.warn("Telegram lead assignment fallback failed for lead {}", lead.getId());
        }
    }

    private String formatMessage(Lead lead, User assignedUser) {
        StringBuilder builder = new StringBuilder();
        builder.append("LeadFix Assignment\n\n");
        builder.append("Customer: ").append(lead.getCustomerName()).append('\n');
        builder.append("Phone: ").append(lead.getCustomerPhone()).append('\n');
        builder.append("Service: ").append(serviceLabel(lead)).append('\n');
        builder.append("Status: ").append(lead.getStatus()).append('\n');
        builder.append("Assigned: ").append(employeeLabel(assignedUser)).append('\n');
        if (lead.getCreatedAt() != null) {
            builder.append("Created: ").append(DATE_FORMATTER.format(lead.getCreatedAt())).append('\n');
        }
        appendDescription(builder, "Problem", lead.getProblemDescription());
        return builder.toString();
    }

    private String serviceLabel(Lead lead) {
        if (lead.getDeviceModel() == null || lead.getDeviceModel().isBlank()) {
            return lead.getDeviceType();
        }
        return lead.getDeviceType() + " - " + lead.getDeviceModel();
    }

    private String employeeLabel(User user) {
        if (user == null) {
            return "Unassigned";
        }
        if (user.getEmail() == null || user.getEmail().isBlank()) {
            return user.getFullName();
        }
        return user.getFullName() + " <" + user.getEmail() + ">";
    }

    private void appendDescription(StringBuilder builder, String label, String value) {
        String preview = preview(value);
        if (preview != null) {
            builder.append('\n').append(label).append(":\n").append(preview);
        }
    }

    private String preview(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim().replace("\r\n", "\n").replace('\r', '\n');
        if (normalized.length() <= DESCRIPTION_PREVIEW_LIMIT) {
            return normalized;
        }
        return normalized.substring(0, DESCRIPTION_PREVIEW_LIMIT).trim() + "...";
    }

    private List<TelegramInlineButton> actionButtons(Lead lead) {
        List<TelegramInlineButton> buttons = new ArrayList<>();
        linkService.leadUrl(lead.getId())
                .ifPresent(url -> buttons.add(new TelegramInlineButton("Open Lead", url)));
        linkService.repairStatusUrl(lead.getPublicStatusToken())
                .ifPresent(url -> buttons.add(new TelegramInlineButton("Open Repair Status", url)));
        return buttons;
    }

    private Map<Long, User> uniqueUsers(List<User> users) {
        Map<Long, User> unique = new LinkedHashMap<>();
        users.stream().filter(user -> user != null && user.getId() != null).forEach(user -> unique.putIfAbsent(user.getId(), user));
        return unique;
    }

    private String formatMissingTelegramMessage(Lead lead, List<User> missingTelegram) {
        String names = missingTelegram.stream().map(this::employeeLabel).collect(Collectors.joining(", "));
        return "LeadFix Telegram fallback\n\n"
                + "Telegram not linked for: " + names + "\n"
                + "Lead: " + lead.getCustomerName() + " - " + serviceLabel(lead);
    }
}
