package com.leadfix.telegram.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class ReminderNotificationScheduler {

    private final ReminderNotificationService notificationService;

    public ReminderNotificationScheduler(ReminderNotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @Scheduled(
            fixedDelayString = "${app.telegram.reminder-fixed-delay-ms:10000}",
            initialDelayString = "${app.telegram.reminder-initial-delay-ms:15000}"
    )
    public void sendDueReminderNotifications() {
        notificationService.sendDueReminderNotifications();
    }
}
