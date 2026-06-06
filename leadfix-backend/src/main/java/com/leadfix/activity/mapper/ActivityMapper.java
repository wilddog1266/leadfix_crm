package com.leadfix.activity.mapper;

import com.leadfix.activity.dto.ActivityResponse;
import com.leadfix.activity.entity.Activity;
import com.leadfix.client.entity.Client;
import com.leadfix.lead.entity.Lead;
import com.leadfix.reminder.entity.Reminder;
import com.leadfix.user.entity.User;
import java.time.Instant;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class ActivityMapper {

    public ActivityResponse toResponse(Activity activity) {
        return toResponse(activity, Map.of(), Map.of(), Map.of(), Map.of(), Map.of());
    }

    public ActivityResponse toResponse(
            Activity activity,
            Map<Long, User> users,
            Map<Long, Lead> leads,
            Map<Long, Client> clients,
            Map<Long, Reminder> reminders,
            Map<Long, Map<String, String>> metadataByActivityId
    ) {
        Long leadId = leadId(activity, metadataByActivityId);
        Long clientId = clientId(activity, metadataByActivityId);
        Long actorUserId = activity.getActorUser() == null ? null : activity.getActorUser().getId();
        Long reminderId = metadataLong(activity, metadataByActivityId, "reminderId");

        User actor = actorUserId == null ? null : users.get(actorUserId);
        Lead lead = leadId == null ? null : leads.get(leadId);
        Client client = clientId == null ? null : clients.get(clientId);
        Reminder reminder = reminderId == null ? null : reminders.get(reminderId);
        Map<String, String> metadata = metadataByActivityId.getOrDefault(activity.getId(), Map.of());

        return new ActivityResponse(
                activity.getId(),
                activity.getCompany().getId(),
                leadId,
                clientId,
                actorUserId,
                activity.getType(),
                activity.getMessage(),
                activity.getMetadataJson(),
                activity.getCreatedAt(),
                actorName(actor, actorUserId),
                actor == null ? null : actor.getEmail(),
                leadTitle(lead, metadata, leadId),
                leadCustomerName(lead, metadata),
                leadCustomerPhone(lead, metadata),
                clientName(client, metadata, clientId),
                clientPhone(client, metadata),
                reminderTitle(reminder, metadata, reminderId),
                reminderDueAt(reminder, metadata)
        );
    }

    private Long leadId(Activity activity, Map<Long, Map<String, String>> metadataByActivityId) {
        if (activity.getLead() != null) {
            return activity.getLead().getId();
        }
        return metadataLong(activity, metadataByActivityId, "leadId");
    }

    private Long clientId(Activity activity, Map<Long, Map<String, String>> metadataByActivityId) {
        if (activity.getClient() != null) {
            return activity.getClient().getId();
        }
        return metadataLong(activity, metadataByActivityId, "clientId");
    }

    private Long metadataLong(Activity activity, Map<Long, Map<String, String>> metadataByActivityId, String key) {
        String value = metadataByActivityId.getOrDefault(activity.getId(), Map.of()).get(key);
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private String actorName(User actor, Long actorUserId) {
        if (actor != null) {
            return actor.getFullName();
        }
        return actorUserId == null ? null : "User #" + actorUserId;
    }

    private String leadTitle(Lead lead, Map<String, String> metadata, Long leadId) {
        String customerName = leadCustomerName(lead, metadata);
        String deviceType = lead == null ? metadata.get("deviceType") : lead.getDeviceType();
        if (customerName != null && deviceType != null && !deviceType.isBlank()) {
            return customerName + " — " + deviceType;
        }
        if (customerName != null) {
            return customerName;
        }
        return leadId == null ? null : "Lead #" + leadId;
    }

    private String leadCustomerName(Lead lead, Map<String, String> metadata) {
        if (lead != null) {
            return lead.getCustomerName();
        }
        return firstNonBlank(metadata.get("customerName"), metadata.get("leadCustomerName"));
    }

    private String leadCustomerPhone(Lead lead, Map<String, String> metadata) {
        if (lead != null) {
            return lead.getCustomerPhone();
        }
        return firstNonBlank(metadata.get("customerPhone"), metadata.get("leadCustomerPhone"));
    }

    private String clientName(Client client, Map<String, String> metadata, Long clientId) {
        if (client != null) {
            return client.getFullName();
        }
        String name = firstNonBlank(metadata.get("fullName"), metadata.get("clientName"));
        if (name != null) {
            return name;
        }
        return clientId == null ? null : "Client #" + clientId;
    }

    private String clientPhone(Client client, Map<String, String> metadata) {
        if (client != null) {
            return client.getPhone();
        }
        return firstNonBlank(metadata.get("phone"), metadata.get("clientPhone"));
    }

    private String reminderTitle(Reminder reminder, Map<String, String> metadata, Long reminderId) {
        if (reminder != null) {
            return reminder.getTitle();
        }
        String title = firstNonBlank(metadata.get("title"), metadata.get("reminderTitle"));
        if (title != null) {
            return title;
        }
        return reminderId == null ? null : "Reminder #" + reminderId;
    }

    private Instant reminderDueAt(Reminder reminder, Map<String, String> metadata) {
        if (reminder != null) {
            return reminder.getDueAt();
        }
        String dueAt = firstNonBlank(metadata.get("dueAt"), metadata.get("reminderDueAt"));
        if (dueAt == null) {
            return null;
        }
        try {
            return Instant.parse(dueAt);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private String firstNonBlank(String first, String second) {
        if (first != null && !first.isBlank()) {
            return first;
        }
        if (second != null && !second.isBlank()) {
            return second;
        }
        return null;
    }
}
