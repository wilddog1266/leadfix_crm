package com.leadfix.client.service;

import com.leadfix.activity.service.ActivityService;
import com.leadfix.client.dto.ClientRequest;
import com.leadfix.client.dto.ClientResponse;
import com.leadfix.client.entity.Client;
import com.leadfix.client.mapper.ClientMapper;
import com.leadfix.client.repository.ClientRepository;
import com.leadfix.client.specification.ClientSpecification;
import com.leadfix.common.exception.BadRequestException;
import com.leadfix.common.export.CsvExportService;
import com.leadfix.common.exception.ConflictException;
import com.leadfix.common.exception.NotFoundException;
import com.leadfix.common.response.PageResponse;
import com.leadfix.common.security.CurrentUser;
import com.leadfix.common.security.RolePermissionService;
import com.leadfix.company.entity.Company;
import com.leadfix.company.repository.CompanyRepository;
import com.leadfix.lead.repository.LeadRepository;
import com.leadfix.reminder.repository.ReminderRepository;
import com.leadfix.user.repository.UserRepository;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ClientService {

    private static final int MAX_PAGE_SIZE = 100;

    private final ClientRepository clientRepository;
    private final CompanyRepository companyRepository;
    private final LeadRepository leadRepository;
    private final ReminderRepository reminderRepository;
    private final UserRepository userRepository;
    private final ClientMapper clientMapper;
    private final ActivityService activityService;
    private final RolePermissionService permissions;
    private final CsvExportService csvExportService;

    public ClientService(
            ClientRepository clientRepository,
            CompanyRepository companyRepository,
            LeadRepository leadRepository,
            ReminderRepository reminderRepository,
            UserRepository userRepository,
            ClientMapper clientMapper,
            ActivityService activityService,
            RolePermissionService permissions,
            CsvExportService csvExportService
    ) {
        this.clientRepository = clientRepository;
        this.companyRepository = companyRepository;
        this.leadRepository = leadRepository;
        this.reminderRepository = reminderRepository;
        this.userRepository = userRepository;
        this.clientMapper = clientMapper;
        this.activityService = activityService;
        this.permissions = permissions;
        this.csvExportService = csvExportService;
    }

    @Transactional
    public ClientResponse create(CurrentUser currentUser, ClientRequest request) {
        permissions.requireManagerOrOwner(currentUser);
        String phone = normalizePhone(request.phone());
        if (clientRepository.existsByCompanyIdAndPhone(currentUser.companyId(), phone)) {
            throw new ConflictException("Client phone is already registered");
        }

        Company company = companyRepository.getReferenceById(currentUser.companyId());
        Client client = new Client(
                company,
                request.fullName(),
                phone,
                request.email(),
                request.source(),
                request.notes()
        );
        Client savedClient = clientRepository.save(client);
        activityService.recordClientCreated(currentUser, savedClient);
        return clientMapper.toResponse(savedClient);
    }

    @Transactional(readOnly = true)
    public PageResponse<ClientResponse> list(CurrentUser currentUser, String search, int page, int size, String sort, boolean includeArchived, boolean archivedOnly) {
        permissions.requireManagerOrOwner(currentUser);
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                parseSort(sort)
        );
        Boolean archivedFilter = includeArchived ? null : (archivedOnly ? Boolean.TRUE : Boolean.FALSE);
        return PageResponse.from(clientRepository.searchByCompany(currentUser.companyId(), normalizeSearch(search), archivedFilter, pageable)
                .map(clientMapper::toResponse));
    }

    @Transactional(readOnly = true)
    public ClientResponse get(CurrentUser currentUser, Long id) {
        Client client = requireClient(currentUser.companyId(), id);
        permissions.requireManagerOrOwner(currentUser);
        return clientMapper.toResponse(client);
    }

    @Transactional(readOnly = true)
    public byte[] exportCsv(CurrentUser currentUser, String search, String sort) {
        permissions.requireManagerOrOwner(currentUser);
        List<Client> clients = clientRepository.findAll(
                ClientSpecification.filter(currentUser.companyId(), normalizeSearch(search)),
                parseSort(sort)
        );

        return csvExportService.export(List.of(
                "Client ID",
                "Full Name",
                "Phone",
                "Email",
                "Source",
                "Created At"
        ), clients.stream()
                .map(client -> List.of(
                        client.getId(),
                        client.getFullName(),
                        client.getPhone(),
                        nullable(client.getEmail()),
                        nullable(client.getSource()),
                        client.getCreatedAt()
                ))
                .toList());
    }

    @Transactional
    public ClientResponse update(CurrentUser currentUser, Long id, ClientRequest request) {
        Client client = requireClient(currentUser.companyId(), id);
        permissions.requireManagerOrOwner(currentUser);
        String phone = normalizePhone(request.phone());
        if (clientRepository.existsByCompanyIdAndPhoneAndIdNot(currentUser.companyId(), phone, id)) {
            throw new ConflictException("Client phone is already registered");
        }

        client.update(request.fullName(), phone, request.email(), request.source(), request.notes());
        activityService.recordClientUpdated(currentUser, client);
        return clientMapper.toResponse(client);
    }

    @Transactional
    public ClientResponse archive(CurrentUser currentUser, Long id) {
        Client client = requireClient(currentUser.companyId(), id);
        permissions.requireManagerOrOwner(currentUser);
        if (client.isArchived()) {
            return clientMapper.toResponse(client);
        }
        Instant now = Instant.now();
        com.leadfix.user.entity.User archivedBy = userRepository.getReferenceById(currentUser.userId());
        client.archive(now, archivedBy);
        reminderRepository.archiveByDirectClient(currentUser.companyId(), id, now);
        reminderRepository.archiveByLeadClient(currentUser.companyId(), id, now);
        leadRepository.archiveByClientId(currentUser.companyId(), id, now);
        activityService.recordClientArchived(currentUser, client);
        return clientMapper.toResponse(client);
    }

    @Transactional
    public ClientResponse restore(CurrentUser currentUser, Long id) {
        Client client = requireClient(currentUser.companyId(), id);
        permissions.requireManagerOrOwner(currentUser);
        if (!client.isArchived()) {
            return clientMapper.toResponse(client);
        }
        client.restore();
        activityService.recordClientRestored(currentUser, client);
        return clientMapper.toResponse(client);
    }

    private Client requireClient(Long companyId, Long id) {
        return clientRepository.findByIdAndCompanyId(id, companyId)
                .orElseThrow(() -> new NotFoundException("Client not found"));
    }

    private String normalizePhone(String phone) {
        return phone.trim();
    }

    private String normalizeSearch(String search) {
        if (search == null || search.isBlank()) {
            return null;
        }
        return search.trim();
    }

    private Object nullable(Object value) {
        return value == null ? "" : value;
    }

    private Sort parseSort(String sort) {
        if (sort == null || sort.isBlank()) {
            return Sort.by(Sort.Direction.DESC, "createdAt");
        }

        String[] parts = sort.split(",", 2);
        String property = switch (parts[0]) {
            case "fullName", "phone", "email", "source", "createdAt", "updatedAt" -> parts[0];
            default -> "createdAt";
        };
        Sort.Direction direction = parts.length > 1 && "asc".equalsIgnoreCase(parts[1])
                ? Sort.Direction.ASC
                : Sort.Direction.DESC;
        return Sort.by(direction, property);
    }
}
