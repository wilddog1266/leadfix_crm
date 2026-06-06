package com.leadfix.note.repository;

import com.leadfix.note.entity.LeadNote;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LeadNoteRepository extends JpaRepository<LeadNote, Long> {

    List<LeadNote> findAllByCompanyIdAndLeadIdOrderByCreatedAtAsc(Long companyId, Long leadId);

    Optional<LeadNote> findByIdAndLeadIdAndCompanyId(Long id, Long leadId, Long companyId);
}
