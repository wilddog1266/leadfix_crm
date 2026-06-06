package com.leadfix.lead.service;

import com.leadfix.client.entity.Client;
import com.leadfix.client.repository.ClientRepository;
import com.leadfix.activity.service.ActivityService;
import com.leadfix.device.entity.Device;
import com.leadfix.device.repository.DeviceRepository;
import com.leadfix.common.export.CsvExportService;
import com.leadfix.common.exception.BadRequestException;
import com.leadfix.common.exception.NotFoundException;
import com.leadfix.common.response.PageResponse;
import com.leadfix.common.security.CurrentUser;
import com.leadfix.common.security.RolePermissionService;
import com.leadfix.company.entity.Company;
import com.leadfix.company.repository.CompanyRepository;
import com.leadfix.lead.dto.LeadCreateRequest;
import com.leadfix.lead.dto.LeadPublicLinkResponse;
import com.leadfix.lead.dto.LeadResponse;
import com.leadfix.lead.dto.LeadUpdateRequest;
import com.leadfix.lead.dto.PublicRepairStatusResponse;
import com.leadfix.lead.entity.Lead;
import com.leadfix.lead.entity.LeadStatus;
import com.leadfix.lead.mapper.LeadMapper;
import com.leadfix.lead.repository.LeadRepository;
import com.leadfix.lead.specification.LeadSpecification;
import com.leadfix.telegram.service.LeadAssignmentNotificationService;
import com.leadfix.user.entity.User;
import com.leadfix.user.entity.UserRole;
import com.leadfix.user.repository.UserRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LeadService {

    private static final int MAX_PAGE_SIZE = 100;

    private final LeadRepository leadRepository;
    private final CompanyRepository companyRepository;
    private final ClientRepository clientRepository;
    private final DeviceRepository deviceRepository;
    private final UserRepository userRepository;
    private final LeadMapper leadMapper;
    private final ActivityService activityService;
    private final RolePermissionService permissions;
    private final CsvExportService csvExportService;
    private final LeadAssignmentNotificationService leadAssignmentNotificationService;

    public LeadService(
            LeadRepository leadRepository,
            CompanyRepository companyRepository,
            ClientRepository clientRepository,
            DeviceRepository deviceRepository,
            UserRepository userRepository,
            LeadMapper leadMapper,
            ActivityService activityService,
            RolePermissionService permissions,
            CsvExportService csvExportService,
            LeadAssignmentNotificationService leadAssignmentNotificationService
    ) {
        this.leadRepository = leadRepository;
        this.companyRepository = companyRepository;
        this.clientRepository = clientRepository;
        this.deviceRepository = deviceRepository;
        this.userRepository = userRepository;
        this.leadMapper = leadMapper;
        this.activityService = activityService;
        this.permissions = permissions;
        this.csvExportService = csvExportService;
        this.leadAssignmentNotificationService = leadAssignmentNotificationService;
    }

    @Transactional
    public LeadResponse create(CurrentUser currentUser, LeadCreateRequest request) {
        permissions.requireManagerOrOwner(currentUser);
        Company company = companyRepository.getReferenceById(currentUser.companyId());
        Client client = resolveClient(currentUser.companyId(), request.clientId());
        Device device = resolveDevice(currentUser.companyId(), request.deviceId(), client);
        if (device == null && client != null) {
            device = autoLinkOrCreateDevice(company, client, request.deviceType(), request.deviceModel());
        }
        List<User> assignees = resolveAssignees(currentUser.companyId(), request.assigneeIds(), request.assignedToUserId());
        User assignedToUser = assignees.isEmpty() ? null : assignees.getFirst();
        User assignedByUser = userRepository.getReferenceById(currentUser.userId());

        Lead lead = new Lead(
                company,
                client,
                device,
                assignedToUser,
                request.customerName(),
                request.customerPhone(),
                request.deviceType(),
                request.deviceModel(),
                request.problemDescription(),
                request.source(),
                request.estimatedPrice(),
                request.finalPrice()
        );
        lead.updateRepairDetails(request.diagnosis(), request.workPerformed(), request.technicianNotes());
        lead.replaceAssignees(assignees, assignedByUser);
        Lead savedLead = leadRepository.save(lead);
        activityService.recordLeadCreated(currentUser, savedLead);
        leadAssignmentNotificationService.notifyAssignedUsers(savedLead, assignees);
        return leadMapper.toResponse(savedLead);
    }

    @Transactional(readOnly = true)
    public PageResponse<LeadResponse> list(
            CurrentUser currentUser,
            String search,
            LeadStatus status,
            Long clientId,
            Long assignedToUserId,
            String source,
            LocalDate createdFrom,
            LocalDate createdTo,
            int page,
            int size,
            String sort
    ) {
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                parseSort(sort)
        );

        return PageResponse.from(leadRepository.findAll(LeadSpecification.filter(
                currentUser.companyId(),
                normalizeNullable(search),
                status,
                clientId,
                permissions.isTechnician(currentUser) ? currentUser.userId() : assignedToUserId,
                normalizeNullable(source),
                startOfDay(createdFrom),
                startOfNextDay(createdTo)
        ), pageable
        ).map(leadMapper::toResponse));
    }

    @Transactional(readOnly = true)
    public LeadResponse get(CurrentUser currentUser, Long id) {
        Lead lead = requireLead(currentUser.companyId(), id);
        permissions.requireCanAccessLead(currentUser, lead);
        return leadMapper.toResponse(lead);
    }

    @Transactional(readOnly = true)
    public byte[] exportCsv(
            CurrentUser currentUser,
            String search,
            LeadStatus status,
            Long clientId,
            Long assignedToUserId,
            String source,
            LocalDate createdFrom,
            LocalDate createdTo,
            String sort
    ) {
        permissions.requireManagerOrOwner(currentUser);
        List<Lead> leads = leadRepository.findAll(LeadSpecification.filter(
                currentUser.companyId(),
                normalizeNullable(search),
                status,
                clientId,
                assignedToUserId,
                normalizeNullable(source),
                startOfDay(createdFrom),
                startOfNextDay(createdTo)
        ), parseSort(sort));

        return csvExportService.export(List.of(
                "Lead ID",
                "Customer Name",
                "Customer Phone",
                "Device Type",
                "Device Model",
                "Status",
                "Source",
                "Estimated Price",
                "Final Price",
                "Effective Price",
                "Assigned Employee",
                "Created At",
                "Updated At"
        ), leads.stream()
                .map(lead -> List.of(
                        lead.getId(),
                        lead.getCustomerName(),
                        lead.getCustomerPhone(),
                        lead.getDeviceType(),
                        nullable(lead.getDeviceModel()),
                        lead.getStatus(),
                        nullable(lead.getSource()),
                        nullable(lead.getEstimatedPrice()),
                        nullable(lead.getFinalPrice()),
                        nullable(effectivePrice(lead)),
                        assignedEmployees(lead.getAssigneeUsers()),
                        lead.getCreatedAt(),
                        lead.getUpdatedAt()
                ))
                .toList());
    }

    @Transactional(readOnly = true)
    public LeadPublicLinkResponse getPublicLink(CurrentUser currentUser, Long id) {
        Lead lead = requireLead(currentUser.companyId(), id);
        permissions.requireManagerOrOwner(currentUser);
        String token = lead.getPublicStatusToken();
        return new LeadPublicLinkResponse(token, "/repair-status/" + token);
    }

    @Transactional(readOnly = true)
    public PublicRepairStatusResponse getPublicRepairStatus(String token) {
        if (token == null || token.isBlank()) {
            throw new NotFoundException("Repair status not found");
        }

        return leadRepository.findByPublicStatusToken(token.trim())
                .map(leadMapper::toPublicRepairStatusResponse)
                .orElseThrow(() -> new NotFoundException("Repair status not found"));
    }

    @Transactional
    public LeadResponse update(CurrentUser currentUser, Long id, LeadUpdateRequest request) {
        Lead lead = requireLead(currentUser.companyId(), id);
        permissions.requireManagerOrOwner(currentUser);
        Client client = resolveClient(currentUser.companyId(), request.clientId());
        Device device = resolveDevice(currentUser.companyId(), request.deviceId(), client);
        List<User> assignees = resolveAssignees(currentUser.companyId(), request.assigneeIds(), request.assignedToUserId());
        User assignedToUser = assignees.isEmpty() ? null : assignees.getFirst();
        Set<Long> previousAssigneeIds = assigneeIds(lead.getAssigneeUsers());
        User assignedByUser = userRepository.getReferenceById(currentUser.userId());

        lead.update(
                client,
                device,
                assignedToUser,
                request.customerName(),
                request.customerPhone(),
                request.deviceType(),
                request.deviceModel(),
                request.problemDescription(),
                request.source(),
                request.estimatedPrice(),
                request.finalPrice()
        );
        lead.updateRepairDetails(request.diagnosis(), request.workPerformed(), request.technicianNotes());
        lead.replaceAssignees(assignees, assignedByUser);
        activityService.recordLeadUpdated(currentUser, lead);
        leadAssignmentNotificationService.notifyAssignedUsers(
                lead,
                assignees.stream().filter(user -> !previousAssigneeIds.contains(user.getId())).toList()
        );
        return leadMapper.toResponse(lead);
    }

    @Transactional
    public LeadResponse updateStatus(CurrentUser currentUser, Long id, LeadStatus status) {
        Lead lead = requireLead(currentUser.companyId(), id);
        permissions.requireCanModifyLead(currentUser, lead);
        LeadStatus previousStatus = lead.getStatus();
        lead.changeStatus(status);
        activityService.recordLeadStatusChanged(currentUser, lead, previousStatus.name(), status.name());
        return leadMapper.toResponse(lead);
    }

    @Transactional
    public void delete(CurrentUser currentUser, Long id) {
        Lead lead = requireLead(currentUser.companyId(), id);
        permissions.requireCanDeleteLead(currentUser);
        Long clientId = lead.getClient() == null ? null : lead.getClient().getId();
        String customerName = lead.getCustomerName();
        String customerPhone = lead.getCustomerPhone();
        String deviceType = lead.getDeviceType();
        activityService.deleteForLead(currentUser.companyId(), id);
        leadRepository.delete(lead);
        activityService.recordLeadDeleted(currentUser, id, clientId, customerName, customerPhone, deviceType);
    }

    private Device autoLinkOrCreateDevice(Company company, Client client, String deviceType, String deviceModel) {
        String cat = deviceType != null ? deviceType.trim() : null;
        String mdl = deviceModel != null ? deviceModel.trim() : null;
        if (cat == null || cat.isEmpty()) {
            return null;
        }
        List<Device> existing = deviceRepository.findByClientIdAndCompanyIdOrderByCreatedAtDesc(client.getId(), company.getId());
        for (Device d : existing) {
            if (deviceMatches(d, cat, mdl)) {
                return d;
            }
        }
        Device newDevice = new Device(company, client, cat, null, mdl, null, null, null, null);
        return deviceRepository.save(newDevice);
    }

    private boolean deviceMatches(Device device, String category, String model) {
        boolean typeMatch = category.equalsIgnoreCase(device.getCategory())
                || category.equalsIgnoreCase(device.getBrand());
        if (!typeMatch) return false;
        if (model == null || model.isEmpty()) return true;
        return model.equalsIgnoreCase(device.getModel());
    }

    private Lead requireLead(Long companyId, Long id) {
        return leadRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new NotFoundException("Lead not found"));
    }

    private Client resolveClient(Long companyId, Long clientId) {
        if (clientId == null) {
            return null;
        }
        Client client = clientRepository.findByIdAndCompanyId(clientId, companyId)
                .orElseThrow(() -> new NotFoundException("Client not found"));
        if (client.isArchived()) {
            throw new BadRequestException("Cannot create or update lead for an archived client");
        }
        return client;
    }

    private Device resolveDevice(Long companyId, Long deviceId, Client client) {
        if (deviceId == null) {
            return null;
        }
        Device device = deviceRepository.findByIdAndCompanyId(deviceId, companyId)
                .orElseThrow(() -> new NotFoundException("Device not found"));
        if (client != null && !device.getClient().getId().equals(client.getId())) {
            throw new BadRequestException("Device does not belong to the selected client");
        }
        return device;
    }

    private User resolveUser(Long companyId, Long userId) {
        if (userId == null) {
            return null;
        }
        return userRepository.findByIdAndCompanyId(userId, companyId)
                .orElseThrow(() -> new NotFoundException("User not found"));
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

    private Set<Long> assigneeIds(List<User> users) {
        return users.stream().map(User::getId).collect(java.util.stream.Collectors.toSet());
    }

    private Instant startOfDay(LocalDate date) {
        return date == null ? null : date.atStartOfDay().toInstant(ZoneOffset.UTC);
    }

    private Instant startOfNextDay(LocalDate date) {
        return date == null ? null : date.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);
    }

    private String normalizeNullable(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private BigDecimal effectivePrice(Lead lead) {
        return lead.getFinalPrice() != null ? lead.getFinalPrice() : lead.getEstimatedPrice();
    }

    private Object nullable(Object value) {
        return value == null ? "" : value;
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
        return users.stream().map(this::assignedEmployee).collect(java.util.stream.Collectors.joining(", "));
    }

    private Sort parseSort(String sort) {
        if (sort == null || sort.isBlank()) {
            return Sort.by(Sort.Direction.DESC, "createdAt");
        }

        String[] parts = sort.split(",", 2);
        String property = switch (parts[0]) {
            case "customerName", "customerPhone", "deviceType", "source", "status", "createdAt", "updatedAt", "completedAt", "cancelledAt" -> parts[0];
            default -> "createdAt";
        };
        Sort.Direction direction = parts.length > 1 && "asc".equalsIgnoreCase(parts[1])
                ? Sort.Direction.ASC
                : Sort.Direction.DESC;
        return Sort.by(direction, property);
    }
}
