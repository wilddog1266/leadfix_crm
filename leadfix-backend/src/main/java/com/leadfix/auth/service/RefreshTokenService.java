package com.leadfix.auth.service;

import com.leadfix.auth.entity.RefreshToken;
import com.leadfix.auth.repository.RefreshTokenRepository;
import com.leadfix.common.exception.UnauthorizedException;
import com.leadfix.common.security.JwtProperties;
import com.leadfix.user.entity.User;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RefreshTokenService {

    private static final String REASON_LOGOUT = "LOGOUT";
    private static final String REASON_REUSE_DETECTED = "REUSE_DETECTED";

    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtProperties jwtProperties;

    public RefreshTokenService(RefreshTokenRepository refreshTokenRepository, JwtProperties jwtProperties) {
        this.refreshTokenRepository = refreshTokenRepository;
        this.jwtProperties = jwtProperties;
    }

    @Transactional
    public String create(User user) {
        return create(user, UUID.randomUUID());
    }

    @Transactional(noRollbackFor = UnauthorizedException.class)
    public RotatedRefreshToken rotate(String rawToken) {
        String oldTokenHash = hash(rawToken);
        RefreshToken currentToken = refreshTokenRepository.findByTokenHash(oldTokenHash)
                .orElseThrow(() -> invalidToken());
        Instant now = Instant.now();

        if (currentToken.getRevokedAt() != null) {
            refreshTokenRepository.revokeActiveFamily(currentToken.getFamilyId(), now, REASON_REUSE_DETECTED);
            throw invalidToken();
        }

        if (!currentToken.getExpiresAt().isAfter(now) || !currentToken.getUser().isEnabled()) {
            throw invalidToken();
        }

        String newRawToken = generateToken();
        String newTokenHash = hash(newRawToken);
        RefreshToken newRefreshToken = refreshTokenRepository.save(new RefreshToken(
                currentToken.getUser(),
                newTokenHash,
                currentToken.getFamilyId(),
                refreshExpiryFrom(now)
        ));
        currentToken.rotate(now, newRefreshToken.getTokenHash());

        return new RotatedRefreshToken(currentToken.getUser(), newRawToken);
    }

    @Transactional
    public void revokeProvidedToken(String rawToken) {
        Optional<RefreshToken> refreshToken = refreshTokenRepository.findByTokenHash(hash(rawToken));
        refreshToken.ifPresent(token -> {
            if (token.getRevokedAt() == null) {
                token.revoke(Instant.now(), REASON_LOGOUT);
            }
        });
    }

    @Transactional
    public int deleteExpiredOrRevokedBefore(Instant olderThan) {
        return refreshTokenRepository.deleteExpiredOrRevokedBefore(olderThan);
    }

    private String create(User user, UUID familyId) {
        String rawToken = generateToken();
        String tokenHash = hash(rawToken);
        refreshTokenRepository.save(new RefreshToken(user, tokenHash, familyId, refreshExpiryFrom(Instant.now())));
        return rawToken;
    }

    private Instant refreshExpiryFrom(Instant now) {
        return now.plusSeconds(jwtProperties.getRefreshTokenTtlDays() * 24 * 60 * 60);
    }

    private String generateToken() {
        String value = UUID.randomUUID() + ":" + UUID.randomUUID();
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private UnauthorizedException invalidToken() {
        return new UnauthorizedException("Invalid refresh token");
    }

    public record RotatedRefreshToken(User user, String rawToken) {
    }

    private String hash(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(rawToken.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available", ex);
        }
    }
}
