package com.leadfix.repair.service;

import com.leadfix.activity.service.ActivityService;
import com.leadfix.common.exception.ForbiddenException;
import com.leadfix.common.exception.NotFoundException;
import com.leadfix.common.security.CurrentUser;
import com.leadfix.common.security.RolePermissionService;
import com.leadfix.company.entity.Company;
import com.leadfix.company.repository.CompanyRepository;
import com.leadfix.lead.entity.Lead;
import com.leadfix.lead.repository.LeadRepository;
import com.leadfix.repair.dto.RepairEventRequest;
import com.leadfix.repair.dto.RepairEventResponse;
import com.leadfix.repair.dto.RepairEventUpdateRequest;
import com.leadfix.repair.entity.RepairEvent;
import com.leadfix.repair.repository.RepairEventRepository;
import com.leadfix.user.entity.User;
import com.leadfix.user.repository.UserRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RepairEventService {

    private final RepairEventRepository repairEventRepository;
    private final LeadRepository leadRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final ActivityService activityService;
    private final RolePermissionService permissions;

    public RepairEventService(
            RepairEventRepository repairEventRepository,
            LeadRepository leadRepository,
            CompanyRepository companyRepository,
            UserRepository userRepository,
            ActivityService activityService,
            RolePermissionService permissions
    ) {
        this.repairEventRepository = repairEventRepository;
        this.leadRepository = leadRepository;
        this.companyRepository = companyRepository;
        this.userRepository = userRepository;
        this.activityService = activityService;
        this.permissions = permissions;
    }

    @Transactional(readOnly = true)
    public List<RepairEventResponse> list(CurrentUser currentUser, Long leadId) {
        Lead lead = requireLead(currentUser.companyId(), leadId);
        permissions.requireCanAccessLead(currentUser, lead);
        return repairEventRepository.findByLeadIdAndCompanyIdOrderByCreatedAtAsc(leadId, currentUser.companyId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public RepairEventResponse create(CurrentUser currentUser, Long leadId, RepairEventRequest request) {
        Lead lead = requireLead(currentUser.companyId(), leadId);
        permissions.requireCanModifyLead(currentUser, lead);
        Company company = companyRepository.getReferenceById(currentUser.companyId());
        User actor = userRepository.getReferenceById(currentUser.userId());

        RepairEvent event = new RepairEvent(company, lead, request.type(), request.description(), actor);
        RepairEvent saved = repairEventRepository.save(event);
        activityService.recordRepairEventAdded(currentUser, lead, saved);
        return toResponse(saved);
    }

    @Transactional
    public RepairEventResponse update(CurrentUser currentUser, Long leadId, Long eventId, RepairEventUpdateRequest request) {
        requireLead(currentUser.companyId(), leadId);
        RepairEvent event = requireEvent(currentUser.companyId(), eventId);
        if (!event.getLead().getId().equals(leadId)) {
            throw new NotFoundException("Repair event not found");
        }
        requireCanEditEvent(currentUser, event);
        event.updateDescription(request.description());
        return toResponse(event);
    }

    @Transactional
    public void delete(CurrentUser currentUser, Long leadId, Long eventId) {
        requireLead(currentUser.companyId(), leadId);
        RepairEvent event = requireEvent(currentUser.companyId(), eventId);
        if (!event.getLead().getId().equals(leadId)) {
            throw new NotFoundException("Repair event not found");
        }
        permissions.requireManagerOrOwner(currentUser);
        repairEventRepository.delete(event);
    }

    private void requireCanEditEvent(CurrentUser currentUser, RepairEvent event) {
        if (permissions.isManagerOrOwner(currentUser)) {
            return;
        }
        if (event.getActorUser() != null && event.getActorUser().getId().equals(currentUser.userId())) {
            return;
        }
        throw new ForbiddenException("You do not have permission to edit this event");
    }

    private RepairEventResponse toResponse(RepairEvent event) {
        User actor = event.getActorUser();
        return new RepairEventResponse(
                event.getId(),
                event.getLead().getId(),
                event.getType(),
                event.getDescription(),
                actor == null ? null : actor.getId(),
                actor == null ? null : actor.getFullName(),
                event.getCreatedAt()
        );
    }

    private Lead requireLead(Long companyId, Long leadId) {
        return leadRepository.findByIdAndCompanyId(leadId, companyId)
                .orElseThrow(() -> new NotFoundException("Lead not found"));
    }

    private RepairEvent requireEvent(Long companyId, Long eventId) {
        return repairEventRepository.findByIdAndCompanyId(eventId, companyId)
                .orElseThrow(() -> new NotFoundException("Repair event not found"));
    }
}
