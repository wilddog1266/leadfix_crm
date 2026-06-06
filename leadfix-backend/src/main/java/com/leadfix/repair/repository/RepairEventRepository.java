package com.leadfix.repair.repository;

import com.leadfix.repair.entity.RepairEvent;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RepairEventRepository extends JpaRepository<RepairEvent, Long> {

    List<RepairEvent> findByLeadIdAndCompanyIdOrderByCreatedAtAsc(Long leadId, Long companyId);

    Optional<RepairEvent> findByIdAndCompanyId(Long id, Long companyId);
}
