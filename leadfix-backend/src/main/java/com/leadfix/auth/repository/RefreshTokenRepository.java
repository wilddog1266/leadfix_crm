package com.leadfix.auth.repository;

import com.leadfix.auth.entity.RefreshToken;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    @Modifying
    @Query("""
            update RefreshToken token
            set token.revokedAt = :revokedAt,
                token.revokedReason = :reason
            where token.familyId = :familyId
              and token.revokedAt is null
            """)
    int revokeActiveFamily(UUID familyId, Instant revokedAt, String reason);

    @Modifying
    @Query("""
            delete from RefreshToken token
            where token.expiresAt < :olderThan
               or (token.revokedAt is not null and token.revokedAt < :olderThan)
            """)
    int deleteExpiredOrRevokedBefore(Instant olderThan);
}
