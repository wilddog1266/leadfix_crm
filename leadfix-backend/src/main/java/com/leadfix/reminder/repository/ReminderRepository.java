package com.leadfix.reminder.repository;

import com.leadfix.reminder.entity.Reminder;
import com.leadfix.reminder.entity.ReminderStatus;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReminderRepository extends JpaRepository<Reminder, Long>, JpaSpecificationExecutor<Reminder> {

    Optional<Reminder> findByIdAndCompanyId(Long id, Long companyId);

    List<Reminder> findByIdInAndCompanyId(Collection<Long> ids, Long companyId);

    List<Reminder> findTop50ByStatusAndArchivedFalseAndDueAtLessThanEqualAndNotificationSentAtIsNullOrderByDueAtAsc(
            ReminderStatus status,
            Instant dueAt
    );

    @Modifying
    @Query("""
            update Reminder r set r.archived = true, r.archivedAt = :now
            where r.company.id = :companyId and r.archived = false
              and r.client.id = :clientId
            """)
    int archiveByDirectClient(
            @Param("companyId") Long companyId,
            @Param("clientId") Long clientId,
            @Param("now") Instant now
    );

    @Modifying
    @Query("""
            update Reminder r set r.archived = true, r.archivedAt = :now
            where r.company.id = :companyId and r.archived = false
              and r.lead.id in (
                  select l.id from Lead l
                  where l.client.id = :clientId and l.company.id = :companyId
              )
            """)
    int archiveByLeadClient(
            @Param("companyId") Long companyId,
            @Param("clientId") Long clientId,
            @Param("now") Instant now
    );
}
