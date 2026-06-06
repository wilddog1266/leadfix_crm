package com.leadfix.reminder.service;

import com.leadfix.activity.service.ActivityService;
import com.leadfix.client.entity.Client;
import com.leadfix.client.repository.ClientRepository;
import com.leadfix.common.export.CsvExportService;
import com.leadfix.common.exception.BadRequestException;
import com.leadfix.common.exception.NotFoundException;
import com.leadfix.common.response.PageResponse;
import com.leadfix.common.security.CurrentUser;
import com.leadfix.common.security.RolePermissionService;
import com.leadfix.company.entity.Company;
import com.leadfix.company.repository.CompanyRepository;
import com.leadfix.lead.entity.Lead;
import com.leadfix.lead.repository.LeadRepository;
import com.leadfix.reminder.dto.ReminderCreateRequest;
import com.leadfix.reminder.dto.ReminderResponse;
import com.leadfix.reminder.dto.ReminderUpdateRequest;
import com.leadfix.reminder.entity.Reminder;
import com.leadfix.reminder.entity.ReminderStatus;
import com.leadfix.reminder.mapper.ReminderMapper;
import com.leadfix.reminder.repository.ReminderRepository;
import com.leadfix.reminder.specification.ReminderSpecification;
import com.leadfix.user.entity.User;
import com.leadfix.user.entity.UserRole;
import com.leadfix.user.repository.UserRepository;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ReminderService {

    private static final int MAX_PAGE_SIZE = 100;

    private final ReminderRepository reminderRepository;
    private final CompanyRepository companyRepository;
    private final LeadRepository leadRepository;
    private final ClientRepository clientRepository;
    private final UserRepository userRepository;
    private final ReminderMapper reminderMapper;
    private final ActivityService activityService;
    private final RolePermissionService permissions;
    private final CsvExportService csvExportService;

    public ReminderService(
            ReminderRepository reminderRepository,
            CompanyRepository companyRepository,
            LeadRepository leadRepository,
            ClientRepository clientRepository,
            UserRepository userRepository,
            ReminderMapper reminderMapper,
            ActivityService activityService,
            RolePermissionService permissions,
            CsvExportService csvExportService
    ) {
        this.reminderRepository = reminderRepository;
        this.companyRepository = companyRepository;
        this.leadRepository = leadRepository;
        this.clientRepository = clientRepository;
        this.userRepository = userRepository;
        this.reminderMapper = reminderMapper;
        this.activityService = activityService;
        this.permissions = permissions;
        this.csvExportService = csvExportService;
    }

    @Transactional
    public ReminderResponse create(CurrentUser currentUser, ReminderCreateRequest request) {
        permissions.requireManagerOrOwner(currentUser);
        validateTarget(request.leadId(), request.clientId());
        Lead lead = resolveLead(currentUser.companyId(), request.leadId());
        Client client = resolveClient(currentUser.companyId(), request.clientId());
        List<User> assignees = resolveAssignees(currentUser.companyId(), request.assigneeIds(), request.assignedToUserId());
        User assignedToUser = assignees.isEmpty() ? null : assignees.getFirst();
        validateAssignedEmployeeTarget(currentUser.companyId(), assignees, client, lead);

        Company company = companyRepository.getReferenceById(currentUser.companyId());
        User createdByUser = userRepository.getReferenceById(currentUser.userId());
        Reminder reminder = reminderRepository.save(new Reminder(
                company,
                lead,
                client,
                assignedToUser,
                request.title(),
                request.description(),
                request.dueAt(),
                createdByUser
        ));
        reminder.replaceAssignees(assignees, createdByUser);
        activityService.recordReminderCreated(currentUser, lead, client, reminder);
        return reminderMapper.toResponse(reminder);
    }

    @Transactional(readOnly = true)
    public PageResponse<ReminderResponse> list(
            CurrentUser currentUser,
            ReminderStatus status,
            Long leadId,
            Long clientId,
            Long assignedToUserId,
            Instant dueFrom,
            Instant dueTo,
            Boolean overdue,
            int page,
            int size,
            String sort
    ) {
        Long effectiveAssignedToUserId = assignedToUserId;
        if (permissions.isTechnician(currentUser)) {
            effectiveAssignedToUserId = currentUser.userId();
        }

        if (leadId != null) {
            Lead lead = resolveLead(currentUser.companyId(), leadId);
            permissions.requireCanAccessLead(currentUser, lead);
        }
        if (clientId != null) {
            permissions.requireManagerOrOwner(currentUser);
            resolveClient(currentUser.companyId(), clientId);
        }
        if (effectiveAssignedToUserId != null) {
            resolveUser(currentUser.companyId(), effectiveAssignedToUserId);
        }

        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                parseSort(sort)
        );
        return PageResponse.from(reminderRepository.findAll(
                ReminderSpecification.filter(currentUser.companyId(), status, leadId, clientId, effectiveAssignedToUserId, dueFrom, dueTo, overdue),
                pageable
        ).map(reminderMapper::toResponse));
    }

    @Transactional(readOnly = true)
    public ReminderResponse get(CurrentUser currentUser, Long id) {
        Reminder reminder = requireReminder(currentUser.companyId(), id);
        permissions.requireCanAccessReminder(currentUser, reminder);
        return reminderMapper.toResponse(reminder);
    }

    @Transactional(readOnly = true)
    public byte[] exportCsv(
            CurrentUser currentUser,
            ReminderStatus status,
            Long leadId,
            Long clientId,
            Long assignedToUserId,
            Instant dueFrom,
            Instant dueTo,
            Boolean overdue,
            String sort
    ) {
        permissions.requireManagerOrOwner(currentUser);

        if (leadId != null) {
            resolveLead(currentUser.companyId(), leadId);
        }
        if (clientId != null) {
            resolveClient(currentUser.companyId(), clientId);
        }
        if (assignedToUserId != null) {
            resolveUser(currentUser.companyId(), assignedToUserId);
        }

        List<Reminder> reminders = reminderRepository.findAll(
                ReminderSpecification.filter(currentUser.companyId(), status, leadId, clientId, assignedToUserId, dueFrom, dueTo, overdue),
                parseSort(sort)
        );

        return csvExportService.export(List.of(
                "Reminder ID",
                "Title",
                "Status",
                "Due At",
                "Assigned Employee",
                "Lead",
                "Client",
                "Created At"
        ), reminders.stream()
                .map(reminder -> List.of(
                        reminder.getId(),
                        reminder.getTitle(),
                        reminder.getStatus(),
                        reminder.getDueAt(),
                        assignedEmployees(reminder.getAssigneeUsers()),
                        leadLabel(reminder.getLead()),
                        clientLabel(reminder.getClient()),
                        reminder.getCreatedAt()
                ))
                .toList());
    }

    @Transactional
    public ReminderResponse update(CurrentUser currentUser, Long id, ReminderUpdateRequest request) {
        permissions.requireManagerOrOwner(currentUser);
        validateTarget(request.leadId(), request.clientId());
        Reminder reminder = requireReminder(currentUser.companyId(), id);
        Lead lead = resolveLead(currentUser.companyId(), request.leadId());
        Client client = resolveClient(currentUser.companyId(), request.clientId());
        List<User> assignees = resolveAssignees(currentUser.companyId(), request.assigneeIds(), request.assignedToUserId());
        User assignedToUser = assignees.isEmpty() ? null : assignees.getFirst();
        validateAssignedEmployeeTarget(currentUser.companyId(), assignees, client, lead);

        reminder.update(lead, client, assignedToUser, request.title(), request.description(), request.dueAt());
        reminder.replaceAssignees(assignees, userRepository.getReferenceById(currentUser.userId()));
        activityService.recordReminderUpdated(currentUser, lead, client, reminder);
        return reminderMapper.toResponse(reminder);
    }

    @Transactional
    public ReminderResponse updateStatus(CurrentUser currentUser, Long id, ReminderStatus status) {
        Reminder reminder = requireReminder(currentUser.companyId(), id);
        permissions.requireCanModifyReminder(currentUser, reminder);
        ReminderStatus previousStatus = reminder.getStatus();
        reminder.changeStatus(status);

        if (status == ReminderStatus.COMPLETED) {
            activityService.recordReminderCompleted(currentUser, reminder.getLead(), reminder.getClient(), reminder);
        } else if (status == ReminderStatus.CANCELLED) {
            activityService.recordReminderCancelled(currentUser, reminder.getLead(), reminder.getClient(), reminder);
        } else if (previousStatus != ReminderStatus.OPEN) {
            activityService.recordReminderReopened(currentUser, reminder.getLead(), reminder.getClient(), reminder);
        } else {
            activityService.recordReminderUpdated(currentUser, reminder.getLead(), reminder.getClient(), reminder);
        }

        return reminderMapper.toResponse(reminder);
    }

    @Transactional
    public void delete(CurrentUser currentUser, Long id) {
        Reminder reminder = requireReminder(currentUser.companyId(), id);
        permissions.requireCanDeleteReminder(currentUser);
        activityService.recordReminderDeleted(currentUser, reminder.getLead(), reminder.getClient(), reminder);
        reminderRepository.delete(reminder);
    }

    private Reminder requireReminder(Long companyId, Long id) {
        return reminderRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new NotFoundException("Reminder not found"));
    }

    private Lead resolveLead(Long companyId, Long leadId) {
        if (leadId == null) {
            return null;
        }
        Lead lead = leadRepository.findByIdAndCompanyId(leadId, companyId)
                .orElseThrow(() -> new NotFoundException("Lead not found"));
        if (lead.isArchived()) {
            throw new BadRequestException("Cannot create reminder for an archived lead");
        }
        return lead;
    }

    private Client resolveClient(Long companyId, Long clientId) {
        if (clientId == null) {
            return null;
        }
        Client client = clientRepository.findByIdAndCompanyId(clientId, companyId)
                .orElseThrow(() -> new NotFoundException("Client not found"));
        if (client.isArchived()) {
            throw new BadRequestException("Cannot create reminder for an archived client");
        }
        return client;
    }

    private User resolveUser(Long companyId, Long userId) {
        if (userId == null) {
            return null;
        }
        return userRepository.findByIdAndCompanyId(userId, companyId)
                .orElseThrow(() -> new NotFoundException("User not found"));
    }

    private void validateTarget(Long leadId, Long clientId) {
        if (leadId == null && clientId == null) {
            throw new BadRequestException("Reminder must be linked to a lead or client");
        }
    }

    private void validateAssignedEmployeeTarget(Long companyId, List<User> assignees, Client client, Lead lead) {
        if (client != null && lead != null && (lead.getClient() == null || !lead.getClient().getId().equals(client.getId()))) {
            throw new BadRequestException("Selected lead must belong to selected client");
        }

        if (assignees == null || assignees.isEmpty()) {
            return;
        }

        if (assignees.stream().anyMatch(user -> user.getRole() == UserRole.OWNER || user.getRole() == UserRole.MANAGER)) {
            return;
        }

        if (client != null && assignees.stream().noneMatch(user -> leadRepository.existsAssignedLeadForClient(companyId, user.getId(), client.getId()))) {
            throw new BadRequestException("Selected client is not accessible to the responsible employee");
        }

        if (lead != null && assignees.stream().noneMatch(user -> leadRepository.existsAssignedLead(lead.getId(), companyId, user.getId()))) {
            throw new BadRequestException("Selected lead is not accessible to the responsible employee");
        }
    }

    private List<User> resolveAssignees(Long companyId, List<Long> assigneeIds, Long assignedToUserId) {
        Set<Long> requestedIds = new LinkedHashSet<>();
        if (assigneeIds != null) {
            requestedIds.addAll(assigneeIds.stream().filter(id -> id != null && id > 0).toList());
        } else if (assignedToUserId != null) {
            requestedIds.add(assignedToUserId);
        }

        if (requestedIds.isEmpty()) {
            return defaultOwnerForOwnerOnlyCompany(companyId);
        }

        List<User> users = userRepository.findByIdInAndCompanyId(requestedIds, companyId);
        if (users.size() != requestedIds.size()) {
            throw new NotFoundException("Assignee not found");
        }
        if (users.stream().anyMatch(user -> !user.isEnabled())) {
            throw new BadRequestException("Disabled users cannot be assigned");
        }
        return requestedIds.stream()
                .map(id -> users.stream()
                        .filter(user -> user.getId().equals(id))
                        .findFirst()
                        .orElseThrow(() -> new NotFoundException("Assignee not found")))
                .toList();
    }

    private List<User> defaultOwnerForOwnerOnlyCompany(Long companyId) {
        List<User> enabledUsers = userRepository.findByCompanyIdOrderByCreatedAtAsc(companyId).stream()
                .filter(User::isEnabled)
                .toList();
        if (enabledUsers.size() == 1 && enabledUsers.getFirst().getRole() == UserRole.OWNER) {
            return enabledUsers;
        }
        return List.of();
    }

    private String assignedEmployee(User user) {
        if (user == null) {
            return "";
        }
        return user.getFullName() + " <" + user.getEmail() + ">";
    }

    private String assignedEmployees(List<User> users) {
        if (users == null || users.isEmpty()) {
            return "";
        }
        return users.stream().map(this::assignedEmployee).collect(Collectors.joining(", "));
    }

    private String leadLabel(Lead lead) {
        if (lead == null) {
            return "";
        }
        String model = lead.getDeviceModel() == null ? "" : " " + lead.getDeviceModel();
        return lead.getCustomerName() + " - " + lead.getDeviceType() + model;
    }

    private String clientLabel(Client client) {
        if (client == null) {
            return "";
        }
        return client.getFullName() + " <" + client.getPhone() + ">";
    }

    private Sort parseSort(String sort) {
        if (sort == null || sort.isBlank()) {
            return Sort.by(Sort.Direction.ASC, "dueAt");
        }

        String[] parts = sort.split(",", 2);
        String property = switch (parts[0]) {
            case "title", "status", "dueAt", "createdAt", "updatedAt", "completedAt" -> parts[0];
            default -> "dueAt";
        };
        Sort.Direction direction = parts.length > 1 && "desc".equalsIgnoreCase(parts[1])
                ? Sort.Direction.DESC
                : Sort.Direction.ASC;
        return Sort.by(direction, property);
    }
}
