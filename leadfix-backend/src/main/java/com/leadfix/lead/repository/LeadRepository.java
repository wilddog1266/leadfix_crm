package com.leadfix.lead.repository;

import com.leadfix.lead.entity.Lead;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LeadRepository extends JpaRepository<Lead, Long>, JpaSpecificationExecutor<Lead> {

    Optional<Lead> findByIdAndCompanyId(Long id, Long companyId);

    Optional<Lead> findByPublicStatusToken(String publicStatusToken);

    List<Lead> findByIdInAndCompanyId(Collection<Long> ids, Long companyId);

    @Query("""
            select count(lead) > 0 from Lead lead
            left join lead.assignees assignee
            where lead.id = :id
              and lead.company.id = :companyId
              and (lead.assignedToUser.id = :assignedToUserId or assignee.user.id = :assignedToUserId)
            """)
    boolean existsAssignedLead(
            @Param("id") Long id,
            @Param("companyId") Long companyId,
            @Param("assignedToUserId") Long assignedToUserId
    );

    @Query("""
            select count(lead) > 0 from Lead lead
            left join lead.assignees assignee
            where lead.company.id = :companyId
              and lead.client.id = :clientId
              and (lead.assignedToUser.id = :assignedToUserId or assignee.user.id = :assignedToUserId)
            """)
    boolean existsAssignedLeadForClient(
            @Param("companyId") Long companyId,
            @Param("assignedToUserId") Long assignedToUserId,
            @Param("clientId") Long clientId
    );

    @Query("""
            select distinct lead from Lead lead
            left join lead.assignees assignee
            where lead.company.id = :companyId
              and (lead.assignedToUser.id = :employeeId or assignee.user.id = :employeeId)
              and (:clientId is null or lead.client.id = :clientId)
              and (
                :search is null
                or :search = ''
                or lower(lead.customerName) like lower(concat('%', :search, '%'))
                or lead.customerPhone like concat('%', :search, '%')
                or lower(lead.deviceType) like lower(concat('%', :search, '%'))
                or lower(lead.deviceModel) like lower(concat('%', :search, '%'))
              )
            """)
    Page<Lead> searchAccessibleByEmployee(
            @Param("companyId") Long companyId,
            @Param("employeeId") Long employeeId,
            @Param("clientId") Long clientId,
            @Param("search") String search,
            Pageable pageable
    );

    long countByDeviceIdAndCompanyId(Long deviceId, Long companyId);

    @Modifying
    @Query("""
            update Lead l set l.archived = true, l.archivedAt = :now
            where l.client.id = :clientId and l.company.id = :companyId and l.archived = false
            """)
    int archiveByClientId(
            @Param("companyId") Long companyId,
            @Param("clientId") Long clientId,
            @Param("now") Instant now
    );

    List<Lead> findByDeviceIdAndCompanyIdOrderByCreatedAtDesc(Long deviceId, Long companyId);

    @Query("""
            select l from Lead l
            left join l.assignees a
            where l.device.id = :deviceId and l.company.id = :companyId
              and (l.assignedToUser.id = :userId or a.user.id = :userId)
            order by l.createdAt desc
            """)
    List<Lead> findAccessibleByTechnicianForDevice(
            @Param("deviceId") Long deviceId,
            @Param("companyId") Long companyId,
            @Param("userId") Long userId
    );
}
