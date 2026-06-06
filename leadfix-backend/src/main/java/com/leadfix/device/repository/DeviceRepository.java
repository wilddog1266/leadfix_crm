package com.leadfix.device.repository;

import com.leadfix.device.entity.Device;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DeviceRepository extends JpaRepository<Device, Long> {

    Optional<Device> findByIdAndCompanyId(Long id, Long companyId);

    List<Device> findByClientIdAndCompanyIdOrderByCreatedAtDesc(Long clientId, Long companyId);

    @Query("""
            select d from Device d
            where d.client.id = :clientId and d.company.id = :companyId
              and exists (
                  select l from Lead l
                  left join l.assignees a
                  where l.device = d
                    and (l.assignedToUser.id = :userId or a.user.id = :userId)
              )
            order by d.createdAt desc
            """)
    List<Device> findAccessibleByTechnician(
            @Param("clientId") Long clientId,
            @Param("companyId") Long companyId,
            @Param("userId") Long userId
    );

    @Query("""
            select count(l) from Lead l
            left join l.assignees a
            where l.device.id = :deviceId and l.company.id = :companyId
              and (l.assignedToUser.id = :userId or a.user.id = :userId)
            """)
    long countAccessibleLeadsByTechnician(
            @Param("deviceId") Long deviceId,
            @Param("companyId") Long companyId,
            @Param("userId") Long userId
    );
}
