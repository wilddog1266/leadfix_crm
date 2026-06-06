package com.leadfix.note.service;

import com.leadfix.activity.service.ActivityService;
import com.leadfix.common.exception.NotFoundException;
import com.leadfix.common.security.CurrentUser;
import com.leadfix.common.security.RolePermissionService;
import com.leadfix.company.entity.Company;
import com.leadfix.company.repository.CompanyRepository;
import com.leadfix.lead.entity.Lead;
import com.leadfix.lead.repository.LeadRepository;
import com.leadfix.note.dto.LeadNoteRequest;
import com.leadfix.note.dto.LeadNoteResponse;
import com.leadfix.note.entity.LeadNote;
import com.leadfix.note.mapper.LeadNoteMapper;
import com.leadfix.note.repository.LeadNoteRepository;
import com.leadfix.user.entity.User;
import com.leadfix.user.repository.UserRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LeadNoteService {

    private final LeadNoteRepository noteRepository;
    private final LeadRepository leadRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final LeadNoteMapper noteMapper;
    private final ActivityService activityService;
    private final RolePermissionService permissions;

    public LeadNoteService(
            LeadNoteRepository noteRepository,
            LeadRepository leadRepository,
            CompanyRepository companyRepository,
            UserRepository userRepository,
            LeadNoteMapper noteMapper,
            ActivityService activityService,
            RolePermissionService permissions
    ) {
        this.noteRepository = noteRepository;
        this.leadRepository = leadRepository;
        this.companyRepository = companyRepository;
        this.userRepository = userRepository;
        this.noteMapper = noteMapper;
        this.activityService = activityService;
        this.permissions = permissions;
    }

    @Transactional
    public LeadNoteResponse create(CurrentUser currentUser, Long leadId, LeadNoteRequest request) {
        Lead lead = requireLead(currentUser.companyId(), leadId);
        permissions.requireCanModifyLead(currentUser, lead);
        Company company = companyRepository.getReferenceById(currentUser.companyId());
        User author = userRepository.getReferenceById(currentUser.userId());
        LeadNote note = noteRepository.save(new LeadNote(company, lead, author, request.content()));
        activityService.recordNoteCreated(currentUser, lead, note.getId());
        return noteMapper.toResponse(note);
    }

    @Transactional(readOnly = true)
    public List<LeadNoteResponse> list(CurrentUser currentUser, Long leadId) {
        Lead lead = requireLead(currentUser.companyId(), leadId);
        permissions.requireCanAccessLead(currentUser, lead);
        return noteRepository.findAllByCompanyIdAndLeadIdOrderByCreatedAtAsc(currentUser.companyId(), leadId)
                .stream()
                .map(noteMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public LeadNoteResponse get(CurrentUser currentUser, Long leadId, Long noteId) {
        Lead lead = requireLead(currentUser.companyId(), leadId);
        permissions.requireCanAccessLead(currentUser, lead);
        return noteMapper.toResponse(requireNote(currentUser.companyId(), leadId, noteId));
    }

    @Transactional
    public LeadNoteResponse update(CurrentUser currentUser, Long leadId, Long noteId, LeadNoteRequest request) {
        Lead lead = requireLead(currentUser.companyId(), leadId);
        permissions.requireCanModifyLead(currentUser, lead);
        LeadNote note = requireNote(currentUser.companyId(), leadId, noteId);
        note.update(request.content());
        activityService.recordNoteUpdated(currentUser, lead, note.getId());
        return noteMapper.toResponse(note);
    }

    @Transactional
    public void delete(CurrentUser currentUser, Long leadId, Long noteId) {
        Lead lead = requireLead(currentUser.companyId(), leadId);
        permissions.requireManagerOrOwner(currentUser);
        LeadNote note = requireNote(currentUser.companyId(), leadId, noteId);
        activityService.recordNoteDeleted(currentUser, lead, note.getId());
        noteRepository.delete(note);
    }

    private Lead requireLead(Long companyId, Long leadId) {
        return leadRepository.findByIdAndCompanyId(leadId, companyId)
                .orElseThrow(() -> new NotFoundException("Lead not found"));
    }

    private LeadNote requireNote(Long companyId, Long leadId, Long noteId) {
        return noteRepository.findByIdAndLeadIdAndCompanyId(noteId, leadId, companyId)
                .orElseThrow(() -> new NotFoundException("Note not found"));
    }
}
