package com.leadfix.auth.service;

import com.leadfix.auth.dto.AccessTokenResponse;
import com.leadfix.auth.dto.AuthResponse;
import com.leadfix.auth.dto.LoginRequest;
import com.leadfix.auth.dto.RegisterRequest;
import com.leadfix.auth.dto.TelegramAuthRequest;
import com.leadfix.auth.dto.TelegramInviteLinkRequest;
import com.leadfix.auth.dto.TelegramWidgetAuthRequest;
import com.leadfix.common.exception.ApiException;
import com.leadfix.common.exception.ConflictException;
import com.leadfix.common.exception.ForbiddenException;
import com.leadfix.common.exception.UnauthorizedException;
import com.leadfix.common.security.CurrentUser;
import com.leadfix.common.security.JwtProperties;
import com.leadfix.common.security.JwtService;
import com.leadfix.company.entity.Company;
import com.leadfix.company.repository.CompanyRepository;
import com.leadfix.telegram.service.TelegramInitDataValidator;
import com.leadfix.telegram.service.TelegramInitDataValidator.ValidatedTelegramUser;
import com.leadfix.user.dto.UserProfileResponse;
import com.leadfix.user.entity.User;
import com.leadfix.user.entity.UserRole;
import com.leadfix.user.repository.UserRepository;
import com.leadfix.user.service.UserProfileMapper;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final String TOKEN_TYPE = "Bearer";

    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final RefreshTokenService refreshTokenService;
    private final UserProfileMapper userProfileMapper;
    private final JwtProperties jwtProperties;
    private final TelegramInitDataValidator telegramInitDataValidator;

    public AuthService(
            CompanyRepository companyRepository,
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            RefreshTokenService refreshTokenService,
            UserProfileMapper userProfileMapper,
            JwtProperties jwtProperties,
            TelegramInitDataValidator telegramInitDataValidator
    ) {
        this.companyRepository = companyRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.refreshTokenService = refreshTokenService;
        this.userProfileMapper = userProfileMapper;
        this.jwtProperties = jwtProperties;
        this.telegramInitDataValidator = telegramInitDataValidator;
    }

    @Transactional
    public AuthSession register(RegisterRequest request) {
        String normalizedEmail = normalizeEmail(request.email());
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("Email is already registered");
        }

        Company company = companyRepository.save(new Company(request.companyName().trim()));
        User user = userRepository.save(new User(
                company,
                normalizedEmail,
                passwordEncoder.encode(request.password()),
                request.fullName().trim(),
                UserRole.OWNER
        ));

        return toAuthSession(user);
    }

    @Transactional
    public AuthSession login(LoginRequest request) {
        User user = userRepository.findByEmailIgnoreCase(normalizeEmail(request.email()))
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password"));

        if (!user.isEnabled() || !passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new UnauthorizedException("Invalid email or password");
        }

        return toAuthSession(user);
    }

    @Transactional
    public AuthSession loginWithTelegram(TelegramAuthRequest request) {
        ValidatedTelegramUser telegramUser = telegramInitDataValidator.validate(request.initData());
        return loginWithValidatedTelegramUser(telegramUser);
    }

    @Transactional
    public AuthSession loginWithTelegramWidget(TelegramWidgetAuthRequest request) {
        ValidatedTelegramUser telegramUser = telegramInitDataValidator.validateWidget(request);
        return loginWithValidatedTelegramUser(telegramUser);
    }

    private AuthSession loginWithValidatedTelegramUser(ValidatedTelegramUser telegramUser) {
        User user = userRepository.findByTelegramUserId(telegramUser.id())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.CONFLICT,
                        "TELEGRAM_ACCOUNT_NOT_LINKED",
                        "Telegram account is not linked to any LeadFix user."
                ));

        if (!user.isEnabled()) {
            throw new UnauthorizedException("Invalid Telegram authentication");
        }

        updateTelegramMetadata(user, telegramUser);
        return toAuthSession(user);
    }

    @Transactional
    public UserProfileResponse linkTelegram(CurrentUser currentUser, TelegramAuthRequest request) {
        ValidatedTelegramUser telegramUser = telegramInitDataValidator.validate(request.initData());
        User user = userRepository.findById(currentUser.userId())
                .orElseThrow(() -> new UnauthorizedException("Invalid session"));

        if (!user.isEnabled() || !user.getCompany().getId().equals(currentUser.companyId())) {
            throw new UnauthorizedException("Invalid session");
        }

        userRepository.findByTelegramUserId(telegramUser.id())
                .filter(existingUser -> !existingUser.getId().equals(user.getId()))
                .ifPresent(existingUser -> {
                    throw new ApiException(
                            HttpStatus.CONFLICT,
                            "TELEGRAM_ACCOUNT_ALREADY_LINKED",
                            "Telegram account is already linked to another user."
                    );
                });

        updateTelegramMetadata(user, telegramUser);
        return userProfileMapper.toResponse(user);
    }

    @Transactional
    public UserProfileResponse linkTelegramInvite(CurrentUser currentUser, TelegramInviteLinkRequest request) {
        ValidatedTelegramUser telegramUser = telegramInitDataValidator.validate(request.initData());
        User inviteUser = userRepository.findByTelegramInviteToken(request.inviteToken().trim())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "TELEGRAM_INVITE_NOT_FOUND",
                        "Telegram invite was not found or has expired."
                ));

        if (!inviteUser.hasPendingTelegramInvite(Instant.now())) {
            inviteUser.clearTelegramInvite();
            throw new ApiException(
                    HttpStatus.NOT_FOUND,
                    "TELEGRAM_INVITE_NOT_FOUND",
                    "Telegram invite was not found or has expired."
            );
        }

        if (!inviteUser.getId().equals(currentUser.userId())
                || !inviteUser.getCompany().getId().equals(currentUser.companyId())) {
            throw new ForbiddenException("This Telegram invite belongs to another CRM user");
        }
        if (!inviteUser.isEnabled()) {
            throw new UnauthorizedException("Invalid session");
        }

        userRepository.findByTelegramUserId(telegramUser.id())
                .filter(existingUser -> !existingUser.getId().equals(inviteUser.getId()))
                .ifPresent(existingUser -> {
                    throw new ApiException(
                            HttpStatus.CONFLICT,
                            "TELEGRAM_ACCOUNT_ALREADY_LINKED",
                            "Telegram account is already linked to another user."
                    );
                });

        updateTelegramMetadata(inviteUser, telegramUser);
        return userProfileMapper.toResponse(inviteUser);
    }

    @Transactional
    public UserProfileResponse unlinkTelegram(CurrentUser currentUser) {
        User user = userRepository.findById(currentUser.userId())
                .orElseThrow(() -> new UnauthorizedException("Invalid session"));

        if (!user.isEnabled() || !user.getCompany().getId().equals(currentUser.companyId())) {
            throw new UnauthorizedException("Invalid session");
        }

        user.unlinkTelegram();
        return userProfileMapper.toResponse(user);
    }

    @Transactional(noRollbackFor = UnauthorizedException.class)
    public AuthSession refresh(String refreshToken) {
        RefreshTokenService.RotatedRefreshToken rotatedToken = refreshTokenService.rotate(refreshToken);
        User user = rotatedToken.user();
        AccessTokenResponse response = new AccessTokenResponse(
                jwtService.createAccessToken(user),
                TOKEN_TYPE,
                accessTtlSeconds()
        );
        return AuthSession.refreshed(response, rotatedToken.rawToken());
    }

    @Transactional
    public void logout(String refreshToken) {
        refreshTokenService.revokeProvidedToken(refreshToken);
    }

    private AuthSession toAuthSession(User user) {
        String accessToken = jwtService.createAccessToken(user);
        String refreshToken = refreshTokenService.create(user);
        UserProfileResponse profile = userProfileMapper.toResponse(user);
        AuthResponse response = new AuthResponse(accessToken, TOKEN_TYPE, accessTtlSeconds(), profile);
        return AuthSession.authenticated(response, refreshToken);
    }

    private long accessTtlSeconds() {
        return jwtProperties.getAccessTokenTtlMinutes() * 60;
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase();
    }

    private void updateTelegramMetadata(User user, ValidatedTelegramUser telegramUser) {
        user.linkTelegram(
                telegramUser.id(),
                telegramUser.chatId(),
                telegramUser.username(),
                telegramUser.firstName(),
                telegramUser.lastName(),
                telegramUser.photoUrl()
        );
    }
}
