package com.leadfix.attachment.repository;

import com.leadfix.attachment.entity.LeadAttachment;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LeadAttachmentRepository extends JpaRepository<LeadAttachment, Long> {

    List<LeadAttachment> findByLeadIdAndCompanyIdOrderByCreatedAtAsc(Long leadId, Long companyId);

    Optional<LeadAttachment> findByIdAndLeadIdAndCompanyId(Long id, Long leadId, Long companyId);
}
