package com.leadfix.reminder.mapper;

import com.leadfix.reminder.dto.ReminderResponse;
import com.leadfix.reminder.entity.Reminder;
import com.leadfix.user.dto.AssigneeResponse;
import com.leadfix.user.entity.User;
import org.springframework.stereotype.Component;

@Component
public class ReminderMapper {

    public ReminderResponse toResponse(Reminder reminder) {
        User primaryAssignee = primaryAssignee(reminder);
        return new ReminderResponse(
                reminder.getId(),
                reminder.getCompany().getId(),
                reminder.getLead() == null ? null : reminder.getLead().getId(),
                reminder.getClient() == null ? null : reminder.getClient().getId(),
                primaryAssignee == null ? null : primaryAssignee.getId(),
                primaryAssignee == null ? null : primaryAssignee.getFullName(),
                primaryAssignee == null ? null : primaryAssignee.getEmail(),
                primaryAssignee == null ? null : primaryAssignee.getRole(),
                reminder.getAssigneeUsers().stream().map(this::toAssigneeResponse).toList(),
                reminder.getTitle(),
                reminder.getDescription(),
                reminder.getDueAt(),
                reminder.getStatus(),
                reminder.getCompletedAt(),
                reminder.getNotificationSentAt(),
                reminder.getNotificationError(),
                reminder.getNotificationAttempts(),
                reminder.getCreatedByUser().getId(),
                reminder.getCreatedAt(),
                reminder.getUpdatedAt()
        );
    }

    private User primaryAssignee(Reminder reminder) {
        return reminder.getAssigneeUsers().stream().findFirst().orElse(null);
    }

    private AssigneeResponse toAssigneeResponse(User user) {
        return new AssigneeResponse(
                user.getId(),
                user.getFullName(),
                user.getEmail(),
                user.getRole(),
                user.getTelegramChatId() != null
        );
    }
}
