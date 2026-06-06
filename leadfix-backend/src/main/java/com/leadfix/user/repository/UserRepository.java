package com.leadfix.user.repository;

import com.leadfix.user.entity.User;
import com.leadfix.user.entity.UserRole;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserRepository extends JpaRepository<User, Long> {

    boolean existsByEmailIgnoreCase(String email);

    Optional<User> findByEmailIgnoreCase(String email);

    Optional<User> findByTelegramUserId(Long telegramUserId);

    Optional<User> findByTelegramInviteToken(String telegramInviteToken);

    Optional<User> findByIdAndCompanyId(Long id, Long companyId);

    List<User> findByCompanyIdOrderByCreatedAtAsc(Long companyId);

    Optional<User> findFirstByCompanyIdAndRoleAndTelegramChatIdIsNotNullOrderByCreatedAtAsc(Long companyId, UserRole role);

    List<User> findByIdInAndCompanyId(Collection<Long> ids, Long companyId);
}
