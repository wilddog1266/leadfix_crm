package com.leadfix.user.service;

import com.leadfix.common.exception.BadRequestException;
import com.leadfix.common.exception.ConflictException;
import com.leadfix.common.exception.ForbiddenException;
import com.leadfix.common.exception.NotFoundException;
import com.leadfix.common.response.PageResponse;
import com.leadfix.common.security.CurrentUser;
import com.leadfix.common.security.RolePermissionService;
import com.leadfix.client.dto.ClientResponse;
import com.leadfix.client.mapper.ClientMapper;
import com.leadfix.client.repository.ClientRepository;
import com.leadfix.lead.dto.LeadResponse;
import com.leadfix.lead.entity.LeadStatus;
import com.leadfix.lead.mapper.LeadMapper;
import com.leadfix.lead.repository.LeadRepository;
import com.leadfix.lead.specification.LeadSpecification;
import com.leadfix.user.dto.UserCreateRequest;
import com.leadfix.user.dto.UserEnabledUpdateRequest;
import com.leadfix.user.dto.TelegramInviteResponse;
import com.leadfix.user.dto.UserProfileResponse;
import com.leadfix.user.dto.UserResponse;
import com.leadfix.user.dto.UserRoleUpdateRequest;
import com.leadfix.user.dto.UserUpdateRequest;
import com.leadfix.user.entity.User;
import com.leadfix.user.entity.UserRole;
import com.leadfix.user.repository.UserRepository;
import com.leadfix.telegram.service.TelegramMiniAppLinkService;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final UserProfileMapper userProfileMapper;
    private final UserMapper userMapper;
    private final RolePermissionService permissions;
    private final PasswordEncoder passwordEncoder;
    private final TelegramMiniAppLinkService telegramMiniAppLinkService;
    private final ClientRepository clientRepository;
    private final LeadRepository leadRepository;
    private final ClientMapper clientMapper;
    private final LeadMapper leadMapper;
    private final SecureRandom secureRandom = new SecureRandom();
    private static final int MAX_SELECTOR_PAGE_SIZE = 50;

    public UserService(
            UserRepository userRepository,
            UserProfileMapper userProfileMapper,
            UserMapper userMapper,
            RolePermissionService permissions,
            PasswordEncoder passwordEncoder,
            TelegramMiniAppLinkService telegramMiniAppLinkService,
            ClientRepository clientRepository,
            LeadRepository leadRepository,
            ClientMapper clientMapper,
            LeadMapper leadMapper
    ) {
        this.userRepository = userRepository;
        this.userProfileMapper = userProfileMapper;
        this.userMapper = userMapper;
        this.permissions = permissions;
        this.passwordEncoder = passwordEncoder;
        this.telegramMiniAppLinkService = telegramMiniAppLinkService;
        this.clientRepository = clientRepository;
        this.leadRepository = leadRepository;
        this.clientMapper = clientMapper;
        this.leadMapper = leadMapper;
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getCurrentProfile(CurrentUser currentUser) {
        User user = userRepository.findById(currentUser.userId())
                .filter(candidate -> candidate.getCompany().getId().equals(currentUser.companyId()))
                .orElseThrow(() -> new NotFoundException("User not found"));
        return userProfileMapper.toResponse(user);
    }

    @Transactional(readOnly = true)
    public List<UserResponse> list(CurrentUser currentUser) {
        permissions.requireCanViewUsers(currentUser);
        return userRepository.findByCompanyIdOrderByCreatedAtAsc(currentUser.companyId())
                .stream()
                .map(user -> userMapper.toResponse(user, permissions.isOwner(currentUser)))
                .toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<ClientResponse> accessibleClients(CurrentUser currentUser, Long employeeId, String search, int page, int size) {
        User employee = findAccessibleEmployee(currentUser, employeeId);
        Pageable pageable = selectorPage(page, size, Sort.unsorted());

        if (employee.getRole() == UserRole.OWNER || employee.getRole() == UserRole.MANAGER) {
            return PageResponse.from(clientRepository.searchByCompany(
                    currentUser.companyId(),
                    normalizeSearch(search),
                    Boolean.FALSE,
                    selectorPage(page, size, Sort.by(Sort.Direction.ASC, "fullName"))
            ).map(clientMapper::toResponse));
        }

        return PageResponse.from(
                clientRepository.searchAccessibleByEmployee(
                        currentUser.companyId(),
                        employee.getId(),
                        normalizeSearch(search),
                        pageable
                ).map(clientMapper::toResponse)
        );
    }

    @Transactional(readOnly = true)
    public PageResponse<LeadResponse> accessibleLeads(CurrentUser currentUser, Long employeeId, Long clientId, String search, int page, int size) {
        User employee = findAccessibleEmployee(currentUser, employeeId);
        Pageable pageable = selectorPage(page, size, Sort.by(Sort.Direction.DESC, "updatedAt"));

        if (employee.getRole() == UserRole.OWNER || employee.getRole() == UserRole.MANAGER) {
            return PageResponse.from(
                    leadRepository.findAll(
                            LeadSpecification.filter(
                                    currentUser.companyId(),
                                    normalizeSearch(search),
                                    (LeadStatus) null,
                                    clientId,
                                    null,
                                    null,
                                    null,
                                    null
                            ),
                            pageable
                    ).map(leadMapper::toResponse)
            );
        }

        return PageResponse.from(
                leadRepository.searchAccessibleByEmployee(
                        currentUser.companyId(),
                        employee.getId(),
                        clientId,
                        normalizeSearch(search),
                        pageable
                ).map(leadMapper::toResponse)
        );
    }

    @Transactional
    public UserResponse create(CurrentUser currentUser, UserCreateRequest request) {
        permissions.requireOwner(currentUser);
        UserRole role = requireAssignableRole(request.role());
        String email = normalizeEmail(request.email());

        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("Email is already registered");
        }

        User owner = currentOwner(currentUser);
        User user = new User(
                owner.getCompany(),
                email,
                passwordEncoder.encode(request.password()),
                request.fullName().trim(),
                role
        );
        user.setTelegramUsername(request.telegramUsername());
        return userMapper.toResponse(userRepository.save(user));
    }

    @Transactional
    public UserResponse update(CurrentUser currentUser, Long id, UserUpdateRequest request) {
        permissions.requireOwner(currentUser);
        User user = findCompanyUser(currentUser, id);
        String email = normalizeEmail(request.email());

        userRepository.findByEmailIgnoreCase(email)
                .filter(existing -> !existing.getId().equals(user.getId()))
                .ifPresent(existing -> {
                    throw new ConflictException("Email is already registered");
                });

        user.setFullName(request.fullName().trim());
        user.setEmail(email);
        user.setTelegramUsername(request.telegramUsername());
        return userMapper.toResponse(user);
    }

    @Transactional
    public UserResponse updateEnabled(CurrentUser currentUser, Long id, UserEnabledUpdateRequest request) {
        permissions.requireOwner(currentUser);
        User user = findCompanyUser(currentUser, id);
        if (user.getId().equals(currentUser.userId()) && Boolean.FALSE.equals(request.enabled())) {
            throw new BadRequestException("Owner cannot disable their own account");
        }
        user.setEnabled(request.enabled());
        return userMapper.toResponse(user);
    }

    @Transactional
    public UserResponse updateRole(CurrentUser currentUser, Long id, UserRoleUpdateRequest request) {
        permissions.requireOwner(currentUser);
        User user = findCompanyUser(currentUser, id);
        UserRole role = requireAssignableRole(request.role());
        if (user.getId().equals(currentUser.userId())) {
            throw new BadRequestException("Owner cannot change their own role");
        }
        user.setRole(role);
        return userMapper.toResponse(user);
    }

    @Transactional
    public TelegramInviteResponse generateTelegramInvite(CurrentUser currentUser, Long id) {
        permissions.requireOwner(currentUser);
        User user = findCompanyUser(currentUser, id);
        Instant now = Instant.now();
        String token = generateUniqueInviteToken();
        user.prepareTelegramInvite(token, now, now.plus(7, ChronoUnit.DAYS));
        return toTelegramInviteResponse(user);
    }

    @Transactional(readOnly = true)
    public TelegramInviteResponse getTelegramInvite(CurrentUser currentUser, Long id) {
        permissions.requireOwner(currentUser);
        User user = findCompanyUser(currentUser, id);
        if (!user.hasPendingTelegramInvite(Instant.now())) {
            throw new NotFoundException("Telegram invite not found");
        }
        return toTelegramInviteResponse(user);
    }

    private User currentOwner(CurrentUser currentUser) {
        return userRepository.findByIdAndCompanyId(currentUser.userId(), currentUser.companyId())
                .orElseThrow(() -> new NotFoundException("User not found"));
    }

    private User findCompanyUser(CurrentUser currentUser, Long id) {
        return userRepository.findByIdAndCompanyId(id, currentUser.companyId())
                .orElseThrow(() -> new NotFoundException("User not found"));
    }

    private User findAccessibleEmployee(CurrentUser currentUser, Long employeeId) {
        User employee = findCompanyUser(currentUser, employeeId);
        if (permissions.isManagerOrOwner(currentUser)) {
            return employee;
        }
        if (permissions.isTechnician(currentUser) && employee.getId().equals(currentUser.userId())) {
            return employee;
        }
        throw new ForbiddenException("You do not have permission to view this employee's work scope");
    }

    private Pageable selectorPage(int page, int size, Sort sort) {
        return PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), MAX_SELECTOR_PAGE_SIZE),
                sort
        );
    }

    private String normalizeSearch(String search) {
        return search == null ? null : search.trim();
    }

    private UserRole requireAssignableRole(UserRole role) {
        if (role == UserRole.OWNER) {
            throw new BadRequestException("Creating or assigning another owner is not supported in MVP");
        }
        return role;
    }

    private TelegramInviteResponse toTelegramInviteResponse(User user) {
        String inviteLink = telegramMiniAppLinkService.telegramInviteUrl(user.getTelegramInviteToken())
                .orElseThrow(() -> new BadRequestException("Telegram Mini App URL is not configured"));
        return new TelegramInviteResponse(
                user.getId(),
                inviteLink,
                user.getTelegramInviteCreatedAt(),
                user.getTelegramInviteExpiresAt()
        );
    }

    private String generateUniqueInviteToken() {
        for (int attempts = 0; attempts < 5; attempts++) {
            byte[] bytes = new byte[32];
            secureRandom.nextBytes(bytes);
            String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
            if (userRepository.findByTelegramInviteToken(token).isEmpty()) {
                return token;
            }
        }
        throw new ConflictException("Could not generate Telegram invite token");
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase();
    }
}
