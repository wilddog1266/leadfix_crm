package com.leadfix.telegram.service;

import com.leadfix.activity.service.ActivityService;
import com.leadfix.client.entity.Client;
import com.leadfix.lead.entity.Lead;
import com.leadfix.reminder.entity.Reminder;
import com.leadfix.reminder.entity.ReminderStatus;
import com.leadfix.reminder.repository.ReminderRepository;
import com.leadfix.telegram.config.TelegramProperties;
import com.leadfix.user.entity.User;
import com.leadfix.user.entity.UserRole;
import com.leadfix.user.repository.UserRepository;
import java.time.Instant;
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
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReminderNotificationService {

    private static final Logger log = LoggerFactory.getLogger(ReminderNotificationService.class);
    private static final int DESCRIPTION_PREVIEW_LIMIT = 400;
    private static final DateTimeFormatter DUE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm 'UTC'")
            .withZone(ZoneOffset.UTC);

    private final ReminderRepository reminderRepository;
    private final TelegramClient telegramClient;
    private final TelegramProperties properties;
    private final ActivityService activityService;
    private final TelegramMiniAppLinkService linkService;
    private final UserRepository userRepository;

    public ReminderNotificationService(
            ReminderRepository reminderRepository,
            TelegramClient telegramClient,
            TelegramProperties properties,
            ActivityService activityService,
            TelegramMiniAppLinkService linkService,
            UserRepository userRepository
    ) {
        this.reminderRepository = reminderRepository;
        this.telegramClient = telegramClient;
        this.properties = properties;
        this.activityService = activityService;
        this.linkService = linkService;
        this.userRepository = userRepository;
    }

    @Transactional
    public int sendDueReminderNotifications() {
        if (!properties.isEnabled()) {
            return 0;
        }
        if (!properties.hasAuthSettings()) {
            log.warn("Telegram reminders are enabled but bot token is missing");
            return 0;
        }

        List<Reminder> reminders = reminderRepository
                .findTop50ByStatusAndArchivedFalseAndDueAtLessThanEqualAndNotificationSentAtIsNullOrderByDueAtAsc(ReminderStatus.OPEN, Instant.now());
        reminders.forEach(this::sendNotification);
        return reminders.size();
    }

    private void sendNotification(Reminder reminder) {
        try {
            List<User> assignees = reminder.getAssigneeUsers();
            List<TelegramInlineButton> buttons = actionButtons(reminder);
            buttons.forEach(button -> log.info(
                    "Telegram reminder inline button generated: label='{}', url='{}', startapp='{}'",
                    button.text(),
                    button.url(),
                    extractStartAppValue(button.url())
            ));
            log.debug(
                    "Sending Telegram reminder notification: reminderId={}, miniAppUrlConfigured={}, inlineButtonCount={}, inlineButtonLabels={}, inlineButtonUrls={}, startAppValues={}",
                    reminder.getId(),
                    properties.getMiniAppUrl() != null && !properties.getMiniAppUrl().isBlank(),
                    buttons.size(),
                    buttons.stream().map(TelegramInlineButton::text).toList(),
                    buttons.stream().map(TelegramInlineButton::url).toList(),
                    buttons.stream().map(button -> extractStartAppValue(button.url())).toList()
            );
            DeliveryResult delivery = sendToAssignees(reminder, assignees, buttons);
            if (delivery.missingCount() > 0 && !delivery.ownerFallbackSent()) {
                throw new TelegramNotificationException("No Telegram fallback recipient available");
            }
            if (delivery.sentCount() == 0 && !delivery.ownerFallbackSent()) {
                String chatId = globalFallbackChatId();
                if (chatId == null) {
                    throw new TelegramNotificationException("No Telegram recipient available");
                }
                telegramClient.sendMessage(chatId, formatMessage(reminder), buttons);
            }
            reminder.markNotificationSent(Instant.now());
            activityService.recordReminderNotificationSent(reminder);
        } catch (RuntimeException ex) {
            String safeMessage = safeError(ex);
            reminder.markNotificationFailed(safeMessage);
            activityService.recordReminderNotificationFailed(reminder, safeMessage);
            log.warn("Telegram reminder notification failed for reminder {}", reminder.getId());
        }
    }

    private String formatMessage(Reminder reminder) {
        StringBuilder builder = new StringBuilder();
        builder.append("\uD83D\uDD14 LeadFix Reminder\n\n");
        builder.append("Title: ").append(reminder.getTitle()).append('\n');
        appendDescription(builder, "Note", reminder.getDescription());

        Lead lead = reminder.getLead();
        if (lead != null) {
            builder.append("Lead: ").append(lead.getCustomerName()).append(" - ").append(serviceLabel(lead)).append('\n');
            appendDescription(builder, "Lead problem", lead.getProblemDescription());
        }

        Client client = reminder.getClient();
        if (client != null) {
            builder.append("Client: ").append(client.getFullName()).append('\n');
        }

        builder.append("Due: ").append(DUE_FORMATTER.format(reminder.getDueAt())).append('\n');
        builder.append("Assigned: ").append(employeeLabels(reminder.getAssigneeUsers())).append('\n');
        builder.append("Status: ").append(reminder.getStatus());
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
            builder.append(label).append(":\n").append(preview).append('\n');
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

    private String globalFallbackChatId() {
        if (properties.getChatId() != null && !properties.getChatId().isBlank()) {
            return properties.getChatId();
        }
        return null;
    }

    private DeliveryResult sendToAssignees(Reminder reminder, List<User> users, List<TelegramInlineButton> buttons) {
        Map<Long, User> uniqueUsers = uniqueUsers(users);
        List<User> missingTelegram = new ArrayList<>();
        int sentCount = 0;

        for (User user : uniqueUsers.values()) {
            if (user.getTelegramChatId() == null) {
                missingTelegram.add(user);
                continue;
            }
            telegramClient.sendMessage(String.valueOf(user.getTelegramChatId()), formatMessage(reminder), buttons);
            sentCount++;
        }

        boolean ownerFallbackSent = !missingTelegram.isEmpty() && sendOwnerFallback(reminder, missingTelegram, buttons);
        return new DeliveryResult(sentCount, ownerFallbackSent, missingTelegram.size());
    }

    private boolean sendOwnerFallback(Reminder reminder, List<User> missingTelegram, List<TelegramInlineButton> buttons) {
        String chatId = userRepository.findFirstByCompanyIdAndRoleAndTelegramChatIdIsNotNullOrderByCreatedAtAsc(
                        reminder.getCompany().getId(),
                        UserRole.OWNER
                )
                .map(owner -> String.valueOf(owner.getTelegramChatId()))
                .orElseGet(this::globalFallbackChatId);

        if (chatId == null) {
            return false;
        }
        telegramClient.sendMessage(chatId, formatMissingTelegramMessage(reminder, missingTelegram), buttons);
        return true;
    }

    private Map<Long, User> uniqueUsers(List<User> users) {
        Map<Long, User> unique = new LinkedHashMap<>();
        users.stream().filter(user -> user != null && user.getId() != null).forEach(user -> unique.putIfAbsent(user.getId(), user));
        return unique;
    }

    private String employeeLabels(List<User> users) {
        if (users == null || users.isEmpty()) {
            return "Unassigned";
        }
        return users.stream().map(this::employeeLabel).collect(Collectors.joining(", "));
    }

    private String formatMissingTelegramMessage(Reminder reminder, List<User> missingTelegram) {
        StringBuilder builder = new StringBuilder();
        builder.append("LeadFix Telegram fallback\n\n");
        builder.append("Telegram not linked for: ")
                .append(missingTelegram.stream().map(this::employeeLabel).collect(Collectors.joining(", ")))
                .append('\n');
        builder.append("Reminder: ").append(reminder.getTitle()).append('\n');
        appendDescription(builder, "Note", reminder.getDescription());

        Lead lead = reminder.getLead();
        if (lead != null) {
            builder.append("Lead: ").append(lead.getCustomerName()).append(" - ").append(serviceLabel(lead)).append('\n');
            appendDescription(builder, "Lead problem", lead.getProblemDescription());
        }

        Client client = reminder.getClient();
        if (client != null) {
            builder.append("Client: ").append(client.getFullName()).append('\n');
        }

        builder.append("Due: ").append(DUE_FORMATTER.format(reminder.getDueAt()));
        return builder.toString();
    }

    private List<TelegramInlineButton> actionButtons(Reminder reminder) {
        List<TelegramInlineButton> buttons = new ArrayList<>();
        Lead lead = reminder.getLead();
        if (lead != null) {
            linkService.leadUrl(lead.getId())
                    .ifPresent(url -> buttons.add(new TelegramInlineButton("Open Lead", url)));
            linkService.repairStatusUrl(lead.getPublicStatusToken())
                    .ifPresent(url -> buttons.add(new TelegramInlineButton("Open Repair Status", url)));
        }

        return buttons;
    }

    private String safeError(RuntimeException ex) {
        String message = ex.getMessage();
        if (message == null || message.isBlank()) {
            return "Telegram notification failed";
        }
        return message.length() > 500 ? message.substring(0, 500) : message;
    }

    private String extractStartAppValue(String url) {
        int index = url.indexOf("startapp=");
        if (index < 0) {
            return "";
        }
        return url.substring(index + "startapp=".length());
    }

    private record DeliveryResult(int sentCount, boolean ownerFallbackSent, int missingCount) {
    }
}
