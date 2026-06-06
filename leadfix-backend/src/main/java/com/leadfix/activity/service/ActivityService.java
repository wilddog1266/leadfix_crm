package com.leadfix.activity.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.leadfix.activity.dto.ActivityResponse;
import com.leadfix.activity.entity.Activity;
import com.leadfix.activity.entity.ActivityType;
import com.leadfix.activity.mapper.ActivityMapper;
import com.leadfix.activity.repository.ActivityRepository;
import com.leadfix.activity.specification.ActivitySpecification;
import com.leadfix.client.entity.Client;
import com.leadfix.client.repository.ClientRepository;
import com.leadfix.device.entity.Device;
import com.leadfix.common.exception.NotFoundException;
import com.leadfix.common.response.PageResponse;
import com.leadfix.common.security.CurrentUser;
import com.leadfix.common.security.RolePermissionService;
import com.leadfix.company.entity.Company;
import com.leadfix.company.repository.CompanyRepository;
import com.leadfix.lead.entity.Lead;
import com.leadfix.lead.repository.LeadRepository;
import com.leadfix.reminder.entity.Reminder;
import com.leadfix.reminder.repository.ReminderRepository;
import com.leadfix.repair.entity.RepairEvent;
import com.leadfix.user.entity.User;
import com.leadfix.user.repository.UserRepository;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ActivityService {

    private static final int MAX_PAGE_SIZE = 100;

    private final ActivityRepository activityRepository;
    private final CompanyRepository companyRepository;
    private final LeadRepository leadRepository;
    private final ClientRepository clientRepository;
    private final UserRepository userRepository;
    private final ReminderRepository reminderRepository;
    private final ActivityMapper activityMapper;
    private final ObjectMapper objectMapper;
    private final RolePermissionService permissions;

    public ActivityService(
            ActivityRepository activityRepository,
            CompanyRepository companyRepository,
            LeadRepository leadRepository,
            ClientRepository clientRepository,
            UserRepository userRepository,
            ReminderRepository reminderRepository,
            ActivityMapper activityMapper,
            ObjectMapper objectMapper,
            RolePermissionService permissions
    ) {
        this.activityRepository = activityRepository;
        this.companyRepository = companyRepository;
        this.leadRepository = leadRepository;
        this.clientRepository = clientRepository;
        this.userRepository = userRepository;
        this.reminderRepository = reminderRepository;
        this.activityMapper = activityMapper;
        this.objectMapper = objectMapper;
        this.permissions = permissions;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordLeadCreated(CurrentUser currentUser, Lead lead) {
        save(currentUser, lead, lead.getClient(), ActivityType.LEAD_CREATED, "Lead created", leadMetadata(lead));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordLeadUpdated(CurrentUser currentUser, Lead lead) {
        save(currentUser, lead, lead.getClient(), ActivityType.LEAD_UPDATED, "Lead updated", leadMetadata(lead));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordLeadStatusChanged(CurrentUser currentUser, Lead lead, String fromStatus, String toStatus) {
        save(currentUser, lead, lead.getClient(), ActivityType.LEAD_STATUS_CHANGED, "Lead status changed", metadata(
                "leadId", lead.getId(),
                "customerName", lead.getCustomerName(),
                "customerPhone", lead.getCustomerPhone(),
                "deviceType", lead.getDeviceType(),
                "oldStatus", fromStatus,
                "newStatus", toStatus
        ));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordLeadDeleted(CurrentUser currentUser, Long leadId, Long clientId, String customerName, String customerPhone, String deviceType) {
        Client client = clientId == null ? null : clientRepository.getReferenceById(clientId);
        save(currentUser, null, client, ActivityType.LEAD_DELETED, "Lead deleted", metadata(
                "leadId", leadId,
                "clientId", clientId,
                "customerName", customerName,
                "customerPhone", customerPhone,
                "deviceType", deviceType
        ));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordNoteCreated(CurrentUser currentUser, Lead lead, Long noteId) {
        save(currentUser, lead, lead.getClient(), ActivityType.NOTE_CREATED, "Note created", metadata("noteId", noteId));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordNoteUpdated(CurrentUser currentUser, Lead lead, Long noteId) {
        save(currentUser, lead, lead.getClient(), ActivityType.NOTE_UPDATED, "Note updated", metadata("noteId", noteId));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordNoteDeleted(CurrentUser currentUser, Lead lead, Long noteId) {
        save(currentUser, lead, lead.getClient(), ActivityType.NOTE_DELETED, "Note deleted", metadata("noteId", noteId));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordAttachmentUploaded(CurrentUser currentUser, Lead lead, Long attachmentId, String fileName, String contentType, long sizeBytes) {
        save(currentUser, lead, lead.getClient(), ActivityType.ATTACHMENT_UPLOADED, "Attachment uploaded", attachmentMetadata(attachmentId, fileName, contentType, sizeBytes));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordAttachmentDeleted(CurrentUser currentUser, Lead lead, Long attachmentId, String fileName, String contentType, long sizeBytes) {
        save(currentUser, lead, lead.getClient(), ActivityType.ATTACHMENT_DELETED, "Attachment deleted", attachmentMetadata(attachmentId, fileName, contentType, sizeBytes));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordDeviceCreated(CurrentUser currentUser, Device device) {
        save(currentUser, null, device.getClient(), ActivityType.DEVICE_CREATED, "Device created", deviceMetadata(device));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordDeviceUpdated(CurrentUser currentUser, Device device) {
        save(currentUser, null, device.getClient(), ActivityType.DEVICE_UPDATED, "Device updated", deviceMetadata(device));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordDeviceDeleted(CurrentUser currentUser, Long deviceId, Long clientId, String displayName) {
        Client client = clientId == null ? null : clientRepository.getReferenceById(clientId);
        save(currentUser, null, client, ActivityType.DEVICE_DELETED, "Device deleted",
                metadata("deviceId", deviceId, "clientId", clientId, "displayName", displayName));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordClientArchived(CurrentUser currentUser, Client client) {
        save(currentUser, null, client, ActivityType.CLIENT_ARCHIVED, "Client archived", clientMetadata(client));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordClientRestored(CurrentUser currentUser, Client client) {
        save(currentUser, null, client, ActivityType.CLIENT_RESTORED, "Client restored", clientMetadata(client));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordClientCreated(CurrentUser currentUser, Client client) {
        save(currentUser, null, client, ActivityType.CLIENT_CREATED, "Client created", clientMetadata(client));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordClientUpdated(CurrentUser currentUser, Client client) {
        save(currentUser, null, client, ActivityType.CLIENT_UPDATED, "Client updated", clientMetadata(client));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordClientDeleted(CurrentUser currentUser, Long clientId, String fullName, String phone) {
        save(currentUser, null, null, ActivityType.CLIENT_DELETED, "Client deleted", metadata("clientId", clientId, "fullName", fullName, "phone", phone));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordReminderCreated(CurrentUser currentUser, Lead lead, Client client, Reminder reminder) {
        save(currentUser, lead, client, ActivityType.REMINDER_CREATED, "Reminder created", reminderMetadata(reminder));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordReminderUpdated(CurrentUser currentUser, Lead lead, Client client, Reminder reminder) {
        save(currentUser, lead, client, ActivityType.REMINDER_UPDATED, "Reminder updated", reminderMetadata(reminder));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordReminderCompleted(CurrentUser currentUser, Lead lead, Client client, Reminder reminder) {
        save(currentUser, lead, client, ActivityType.REMINDER_COMPLETED, "Reminder completed", reminderMetadata(reminder));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordReminderCancelled(CurrentUser currentUser, Lead lead, Client client, Reminder reminder) {
        save(currentUser, lead, client, ActivityType.REMINDER_CANCELLED, "Reminder cancelled", reminderMetadata(reminder));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordReminderReopened(CurrentUser currentUser, Lead lead, Client client, Reminder reminder) {
        save(currentUser, lead, client, ActivityType.REMINDER_REOPENED, "Reminder reopened", reminderMetadata(reminder));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordReminderDeleted(CurrentUser currentUser, Lead lead, Client client, Reminder reminder) {
        save(currentUser, lead, client, ActivityType.REMINDER_DELETED, "Reminder deleted", reminderMetadata(reminder));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordReminderNotificationSent(Reminder reminder) {
        saveSystem(
                reminder.getCompany(),
                reminder.getLead(),
                reminder.getClient(),
                ActivityType.REMINDER_NOTIFICATION_SENT,
                "Reminder Telegram notification sent",
                reminderMetadata(reminder)
        );
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordReminderNotificationFailed(Reminder reminder, String error) {
        saveSystem(
                reminder.getCompany(),
                reminder.getLead(),
                reminder.getClient(),
                ActivityType.REMINDER_NOTIFICATION_FAILED,
                "Reminder Telegram notification failed",
                metadata(
                        "reminderId", reminder.getId(),
                        "leadId", reminder.getLead() == null ? null : reminder.getLead().getId(),
                        "clientId", reminder.getClient() == null ? null : reminder.getClient().getId(),
                        "title", reminder.getTitle(),
                        "dueAt", reminder.getDueAt(),
                        "error", error
                )
        );
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void recordRepairEventAdded(CurrentUser currentUser, Lead lead, RepairEvent event) {
        save(currentUser, lead, lead.getClient(), ActivityType.REPAIR_EVENT_ADDED, "Repair event added",
                metadata("leadId", lead.getId(), "repairEventId", event.getId(), "eventType", event.getType().name()));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void deleteForLead(Long companyId, Long leadId) {
        activityRepository.deleteAllByCompanyIdAndLeadId(companyId, leadId);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void deleteForClient(Long companyId, Long clientId) {
        activityRepository.deleteAllByCompanyIdAndClientId(companyId, clientId);
    }

    @Transactional(readOnly = true)
    public PageResponse<ActivityResponse> listForLead(CurrentUser currentUser, Long leadId, ActivityType type, int page, int size, String sort) {
        Lead lead = requireLead(currentUser.companyId(), leadId);
        permissions.requireCanAccessLead(currentUser, lead);
        return list(currentUser, leadId, null, null, type, null, null, page, size, sort);
    }

    @Transactional(readOnly = true)
    public PageResponse<ActivityResponse> list(
            CurrentUser currentUser,
            Long leadId,
            Long clientId,
            Long actorUserId,
            ActivityType type,
            Instant createdFrom,
            Instant createdTo,
            int page,
            int size,
            String sort
    ) {
        if (leadId != null) {
            Lead lead = requireLead(currentUser.companyId(), leadId);
            permissions.requireCanAccessLead(currentUser, lead);
        } else {
            permissions.requireCanViewGlobalActivities(currentUser);
        }
        if (clientId != null) {
            permissions.requireManagerOrOwner(currentUser);
            requireClient(currentUser.companyId(), clientId);
        }
        if (actorUserId != null) {
            permissions.requireManagerOrOwner(currentUser);
            requireUser(currentUser.companyId(), actorUserId);
        }

        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                parseSort(sort)
        );

        Page<Activity> activities = activityRepository.findAll(
                ActivitySpecification.filter(currentUser.companyId(), leadId, clientId, actorUserId, type, createdFrom, createdTo),
                pageable
        );
        List<ActivityResponse> responses = enrich(currentUser.companyId(), activities.getContent());
        return new PageResponse<>(
                responses,
                activities.getNumber(),
                activities.getSize(),
                activities.getTotalElements(),
                activities.getTotalPages(),
                activities.isFirst(),
                activities.isLast()
        );
    }

    private List<ActivityResponse> enrich(Long companyId, List<Activity> activities) {
        Map<Long, Map<String, String>> metadata = activities.stream()
                .collect(Collectors.toMap(Activity::getId, activity -> parseMetadata(activity.getMetadataJson())));

        Set<Long> userIds = ids(activities.stream()
                .map(activity -> activity.getActorUser() == null ? null : activity.getActorUser().getId())
                .toList());
        Set<Long> leadIds = ids(activities.stream()
                .map(activity -> activity.getLead() == null ? metadataLong(metadata.get(activity.getId()), "leadId") : activity.getLead().getId())
                .toList());
        Set<Long> clientIds = ids(activities.stream()
                .map(activity -> activity.getClient() == null ? metadataLong(metadata.get(activity.getId()), "clientId") : activity.getClient().getId())
                .toList());
        Set<Long> reminderIds = ids(activities.stream()
                .map(activity -> metadataLong(metadata.get(activity.getId()), "reminderId"))
                .toList());

        Map<Long, User> users = byId(userRepository.findByIdInAndCompanyId(userIds, companyId), User::getId);
        Map<Long, Lead> leads = byId(leadRepository.findByIdInAndCompanyId(leadIds, companyId), Lead::getId);
        Map<Long, Client> clients = byId(clientRepository.findByIdInAndCompanyId(clientIds, companyId), Client::getId);
        Map<Long, Reminder> reminders = byId(reminderRepository.findByIdInAndCompanyId(reminderIds, companyId), Reminder::getId);

        return activities.stream()
                .map(activity -> activityMapper.toResponse(activity, users, leads, clients, reminders, metadata))
                .toList();
    }

    private void save(CurrentUser currentUser, Lead lead, Client client, ActivityType type, String message, String metadataJson) {
        Company company = companyRepository.getReferenceById(currentUser.companyId());
        User actor = userRepository.getReferenceById(currentUser.userId());
        activityRepository.save(new Activity(company, lead, client, actor, type, message, metadataJson));
    }

    private void saveSystem(Company company, Lead lead, Client client, ActivityType type, String message, String metadataJson) {
        activityRepository.save(new Activity(company, lead, client, null, type, message, metadataJson));
    }

    private Lead requireLead(Long companyId, Long leadId) {
        return leadRepository.findByIdAndCompanyId(leadId, companyId)
                .orElseThrow(() -> new NotFoundException("Lead not found"));
    }

    private Client requireClient(Long companyId, Long clientId) {
        return clientRepository.findByIdAndCompanyId(clientId, companyId)
                .orElseThrow(() -> new NotFoundException("Client not found"));
    }

    private User requireUser(Long companyId, Long userId) {
        return userRepository.findByIdAndCompanyId(userId, companyId)
                .orElseThrow(() -> new NotFoundException("User not found"));
    }

    private Sort parseSort(String sort) {
        if (sort == null || sort.isBlank()) {
            return Sort.by(Sort.Direction.DESC, "createdAt");
        }

        String[] parts = sort.split(",", 2);
        String property = switch (parts[0]) {
            case "type", "createdAt" -> parts[0];
            default -> "createdAt";
        };
        Sort.Direction direction = parts.length > 1 && "asc".equalsIgnoreCase(parts[1])
                ? Sort.Direction.ASC
                : Sort.Direction.DESC;
        return Sort.by(direction, property);
    }

    private String metadata(Object... values) {
        if (values.length == 0) {
            return null;
        }

        StringBuilder builder = new StringBuilder("{");
        for (int i = 0; i < values.length; i += 2) {
            if (i > 0) {
                builder.append(',');
            }
            builder.append('"').append(values[i]).append('"').append(':');
            Object value = values[i + 1];
            if (value == null) {
                builder.append("null");
            } else {
                builder.append('"').append(escape(String.valueOf(value))).append('"');
            }
        }
        return builder.append('}').toString();
    }

    private String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private String leadMetadata(Lead lead) {
        return metadata(
                "leadId", lead.getId(),
                "clientId", lead.getClient() == null ? null : lead.getClient().getId(),
                "customerName", lead.getCustomerName(),
                "customerPhone", lead.getCustomerPhone(),
                "deviceType", lead.getDeviceType()
        );
    }

    private String clientMetadata(Client client) {
        return metadata("clientId", client.getId(), "fullName", client.getFullName(), "phone", client.getPhone());
    }

    private String reminderMetadata(Reminder reminder) {
        return metadata(
                "reminderId", reminder.getId(),
                "leadId", reminder.getLead() == null ? null : reminder.getLead().getId(),
                "clientId", reminder.getClient() == null ? null : reminder.getClient().getId(),
                "title", reminder.getTitle(),
                "dueAt", reminder.getDueAt()
        );
    }

    private String deviceMetadata(Device device) {
        return metadata(
                "deviceId", device.getId(),
                "clientId", device.getClient().getId(),
                "displayName", device.displayName(),
                "brand", device.getBrand(),
                "model", device.getModel(),
                "category", device.getCategory()
        );
    }

    private String attachmentMetadata(Long attachmentId, String fileName, String contentType, long sizeBytes) {
        return metadata(
                "attachmentId", attachmentId,
                "fileName", fileName,
                "contentType", contentType,
                "sizeBytes", sizeBytes
        );
    }

    private Map<String, String> parseMetadata(String metadataJson) {
        if (metadataJson == null || metadataJson.isBlank()) {
            return Map.of();
        }
        try {
            Map<String, Object> values = objectMapper.readValue(metadataJson, new TypeReference<>() {
            });
            Map<String, String> parsed = new HashMap<>();
            values.forEach((key, value) -> {
                if (value != null) {
                    parsed.put(key, String.valueOf(value));
                }
            });
            return parsed;
        } catch (RuntimeException | java.io.IOException ignored) {
            return Map.of();
        }
    }

    private Long metadataLong(Map<String, String> metadata, String key) {
        if (metadata == null) {
            return null;
        }
        String value = metadata.get(key);
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private Set<Long> ids(Collection<Long> values) {
        return values.stream()
                .filter(Objects::nonNull)
                .collect(Collectors.toCollection(HashSet::new));
    }

    private <T> Map<Long, T> byId(List<T> values, Function<T, Long> idExtractor) {
        return values.stream().collect(Collectors.toMap(idExtractor, Function.identity()));
    }
}
