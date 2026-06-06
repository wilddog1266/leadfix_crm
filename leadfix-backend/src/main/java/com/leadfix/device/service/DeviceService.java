package com.leadfix.device.service;

import com.leadfix.activity.service.ActivityService;
import com.leadfix.client.entity.Client;
import com.leadfix.client.repository.ClientRepository;
import com.leadfix.common.exception.NotFoundException;
import com.leadfix.common.security.CurrentUser;
import com.leadfix.common.security.RolePermissionService;
import com.leadfix.company.entity.Company;
import com.leadfix.company.repository.CompanyRepository;
import com.leadfix.device.dto.DeviceRepairHistoryItem;
import com.leadfix.device.dto.DeviceRequest;
import com.leadfix.device.dto.DeviceResponse;
import com.leadfix.device.entity.Device;
import com.leadfix.device.repository.DeviceRepository;
import com.leadfix.lead.entity.Lead;
import com.leadfix.lead.repository.LeadRepository;
import com.leadfix.user.dto.AssigneeResponse;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DeviceService {

    private final DeviceRepository deviceRepository;
    private final ClientRepository clientRepository;
    private final CompanyRepository companyRepository;
    private final LeadRepository leadRepository;
    private final ActivityService activityService;
    private final RolePermissionService permissions;

    public DeviceService(
            DeviceRepository deviceRepository,
            ClientRepository clientRepository,
            CompanyRepository companyRepository,
            LeadRepository leadRepository,
            ActivityService activityService,
            RolePermissionService permissions
    ) {
        this.deviceRepository = deviceRepository;
        this.clientRepository = clientRepository;
        this.companyRepository = companyRepository;
        this.leadRepository = leadRepository;
        this.activityService = activityService;
        this.permissions = permissions;
    }

    @Transactional(readOnly = true)
    public List<DeviceResponse> listForClient(CurrentUser currentUser, Long clientId) {
        requireClient(currentUser.companyId(), clientId);
        List<Device> devices;
        if (permissions.isTechnician(currentUser)) {
            devices = deviceRepository.findAccessibleByTechnician(clientId, currentUser.companyId(), currentUser.userId());
        } else {
            devices = deviceRepository.findByClientIdAndCompanyIdOrderByCreatedAtDesc(clientId, currentUser.companyId());
        }
        return devices.stream().map(d -> toResponse(d, currentUser.companyId())).toList();
    }

    @Transactional
    public DeviceResponse create(CurrentUser currentUser, Long clientId, DeviceRequest request) {
        permissions.requireManagerOrOwner(currentUser);
        Client client = requireClient(currentUser.companyId(), clientId);
        Company company = companyRepository.getReferenceById(currentUser.companyId());

        Device device = new Device(
                company, client,
                request.category(), request.brand(), request.model(),
                request.serialNumber(), request.imei(), request.color(), request.notes()
        );
        Device saved = deviceRepository.save(device);
        activityService.recordDeviceCreated(currentUser, saved);
        return toResponse(saved, currentUser.companyId());
    }

    @Transactional(readOnly = true)
    public DeviceResponse get(CurrentUser currentUser, Long deviceId) {
        Device device = requireDevice(currentUser.companyId(), deviceId);
        requireCanAccessDevice(currentUser, deviceId);
        return toResponse(device, currentUser.companyId());
    }

    @Transactional
    public DeviceResponse update(CurrentUser currentUser, Long deviceId, DeviceRequest request) {
        permissions.requireManagerOrOwner(currentUser);
        Device device = requireDevice(currentUser.companyId(), deviceId);
        device.update(request.category(), request.brand(), request.model(),
                request.serialNumber(), request.imei(), request.color(), request.notes());
        activityService.recordDeviceUpdated(currentUser, device);
        return toResponse(device, currentUser.companyId());
    }

    @Transactional
    public void delete(CurrentUser currentUser, Long deviceId) {
        permissions.requireManagerOrOwner(currentUser);
        Device device = requireDevice(currentUser.companyId(), deviceId);
        String displayName = device.displayName();
        Long clientId = device.getClient().getId();
        deviceRepository.delete(device);
        activityService.recordDeviceDeleted(currentUser, deviceId, clientId, displayName);
    }

    @Transactional(readOnly = true)
    public List<DeviceRepairHistoryItem> repairHistory(CurrentUser currentUser, Long deviceId) {
        requireDevice(currentUser.companyId(), deviceId);
        requireCanAccessDevice(currentUser, deviceId);
        List<Lead> leads;
        if (permissions.isTechnician(currentUser)) {
            leads = leadRepository.findAccessibleByTechnicianForDevice(deviceId, currentUser.companyId(), currentUser.userId());
        } else {
            leads = leadRepository.findByDeviceIdAndCompanyIdOrderByCreatedAtDesc(deviceId, currentUser.companyId());
        }
        return leads.stream().map(this::toHistoryItem).toList();
    }

    private DeviceResponse toResponse(Device device, Long companyId) {
        long repairCount = leadRepository.countByDeviceIdAndCompanyId(device.getId(), companyId);
        return new DeviceResponse(
                device.getId(),
                device.getCompany().getId(),
                device.getClient().getId(),
                device.getCategory(),
                device.getBrand(),
                device.getModel(),
                device.getSerialNumber(),
                device.getImei(),
                device.getColor(),
                device.getNotes(),
                device.displayName(),
                repairCount,
                device.getCreatedAt(),
                device.getUpdatedAt()
        );
    }

    private DeviceRepairHistoryItem toHistoryItem(Lead lead) {
        List<AssigneeResponse> assignees = lead.getAssigneeUsers().stream()
                .map(u -> new AssigneeResponse(u.getId(), u.getFullName(), u.getEmail(), u.getRole(), u.getTelegramChatId() != null))
                .toList();
        java.math.BigDecimal effective = lead.getFinalPrice() != null ? lead.getFinalPrice() : lead.getEstimatedPrice();
        return new DeviceRepairHistoryItem(
                lead.getId(),
                lead.getCustomerName(),
                lead.getCustomerPhone(),
                lead.getProblemDescription(),
                lead.getStatus(),
                lead.getEstimatedPrice(),
                lead.getFinalPrice(),
                effective,
                assignees,
                lead.getCreatedAt(),
                lead.getCompletedAt(),
                lead.getCancelledAt()
        );
    }

    private void requireCanAccessDevice(CurrentUser currentUser, Long deviceId) {
        if (permissions.isTechnician(currentUser)) {
            long count = deviceRepository.countAccessibleLeadsByTechnician(deviceId, currentUser.companyId(), currentUser.userId());
            if (count == 0) {
                throw new com.leadfix.common.exception.ForbiddenException("You do not have permission to access this device");
            }
        }
    }

    private Device requireDevice(Long companyId, Long deviceId) {
        return deviceRepository.findByIdAndCompanyId(deviceId, companyId)
                .orElseThrow(() -> new NotFoundException("Device not found"));
    }

    private Client requireClient(Long companyId, Long clientId) {
        return clientRepository.findByIdAndCompanyId(clientId, companyId)
                .orElseThrow(() -> new NotFoundException("Client not found"));
    }
}
