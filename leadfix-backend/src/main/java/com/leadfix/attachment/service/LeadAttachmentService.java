package com.leadfix.attachment.service;

import com.leadfix.activity.service.ActivityService;
import com.leadfix.attachment.config.FileStorageProperties;
import com.leadfix.attachment.dto.AttachmentDownload;
import com.leadfix.attachment.dto.LeadAttachmentResponse;
import com.leadfix.attachment.entity.LeadAttachment;
import com.leadfix.attachment.mapper.LeadAttachmentMapper;
import com.leadfix.attachment.repository.LeadAttachmentRepository;
import com.leadfix.common.exception.BadRequestException;
import com.leadfix.common.exception.NotFoundException;
import com.leadfix.common.security.CurrentUser;
import com.leadfix.common.security.RolePermissionService;
import com.leadfix.company.entity.Company;
import com.leadfix.company.repository.CompanyRepository;
import com.leadfix.lead.entity.Lead;
import com.leadfix.lead.repository.LeadRepository;
import com.leadfix.user.entity.User;
import com.leadfix.user.repository.UserRepository;
import java.util.List;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

@Service
public class LeadAttachmentService {

    private final LeadAttachmentRepository attachmentRepository;
    private final LeadRepository leadRepository;
    private final CompanyRepository companyRepository;
    private final UserRepository userRepository;
    private final FileStorageProperties properties;
    private final FileStorageService fileStorageService;
    private final LeadAttachmentMapper attachmentMapper;
    private final ActivityService activityService;
    private final RolePermissionService permissions;

    public LeadAttachmentService(
            LeadAttachmentRepository attachmentRepository,
            LeadRepository leadRepository,
            CompanyRepository companyRepository,
            UserRepository userRepository,
            FileStorageProperties properties,
            FileStorageService fileStorageService,
            LeadAttachmentMapper attachmentMapper,
            ActivityService activityService,
            RolePermissionService permissions
    ) {
        this.attachmentRepository = attachmentRepository;
        this.leadRepository = leadRepository;
        this.companyRepository = companyRepository;
        this.userRepository = userRepository;
        this.properties = properties;
        this.fileStorageService = fileStorageService;
        this.attachmentMapper = attachmentMapper;
        this.activityService = activityService;
        this.permissions = permissions;
    }

    @Transactional
    public LeadAttachmentResponse upload(CurrentUser currentUser, Long leadId, MultipartFile file) {
        Lead lead = requireLead(currentUser.companyId(), leadId);
        permissions.requireCanModifyLead(currentUser, lead);
        validate(file);

        String originalFileName = sanitizeFileName(file.getOriginalFilename());
        FileStorageService.StoredFile storedFile = fileStorageService.store(
                currentUser.companyId(),
                leadId,
                originalFileName,
                file
        );

        Company company = companyRepository.getReferenceById(currentUser.companyId());
        User uploadedBy = userRepository.getReferenceById(currentUser.userId());
        LeadAttachment attachment = new LeadAttachment(
                company,
                lead,
                uploadedBy,
                originalFileName,
                storedFile.storedFileName(),
                file.getContentType(),
                file.getSize(),
                storedFile.storagePath()
        );

        LeadAttachment saved = attachmentRepository.save(attachment);
        activityService.recordAttachmentUploaded(currentUser, lead, saved.getId(), saved.getOriginalFileName(), saved.getContentType(), saved.getSizeBytes());
        return attachmentMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<LeadAttachmentResponse> list(CurrentUser currentUser, Long leadId) {
        Lead lead = requireLead(currentUser.companyId(), leadId);
        permissions.requireCanAccessLead(currentUser, lead);
        return attachmentRepository.findByLeadIdAndCompanyIdOrderByCreatedAtAsc(leadId, currentUser.companyId())
                .stream()
                .map(attachmentMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public AttachmentDownload download(CurrentUser currentUser, Long leadId, Long attachmentId) {
        LeadAttachment attachment = requireAttachment(currentUser.companyId(), leadId, attachmentId);
        permissions.requireCanAccessLead(currentUser, attachment.getLead());
        Resource resource = fileStorageService.load(attachment.getStoragePath());
        return new AttachmentDownload(
                resource,
                attachment.getOriginalFileName(),
                attachment.getContentType(),
                attachment.getSizeBytes()
        );
    }

    @Transactional
    public void delete(CurrentUser currentUser, Long leadId, Long attachmentId) {
        LeadAttachment attachment = requireAttachment(currentUser.companyId(), leadId, attachmentId);
        Lead lead = attachment.getLead();
        permissions.requireManagerOrOwner(currentUser);
        String storagePath = attachment.getStoragePath();
        String originalFileName = attachment.getOriginalFileName();
        String contentType = attachment.getContentType();
        long sizeBytes = attachment.getSizeBytes();

        attachmentRepository.delete(attachment);
        activityService.recordAttachmentDeleted(currentUser, lead, attachmentId, originalFileName, contentType, sizeBytes);
        fileStorageService.delete(storagePath);
    }

    private Lead requireLead(Long companyId, Long leadId) {
        return leadRepository.findByIdAndCompanyId(leadId, companyId)
                .orElseThrow(() -> new NotFoundException("Lead not found"));
    }

    private LeadAttachment requireAttachment(Long companyId, Long leadId, Long attachmentId) {
        requireLead(companyId, leadId);
        return attachmentRepository.findByIdAndLeadIdAndCompanyId(attachmentId, leadId, companyId)
                .orElseThrow(() -> new NotFoundException("Attachment not found"));
    }

    private void validate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("File is required");
        }
        if (file.getSize() > properties.maxSizeBytes()) {
            throw new BadRequestException("File is too large");
        }
        String contentType = file.getContentType();
        if (contentType == null || !properties.getAllowedTypes().contains(contentType)) {
            throw new BadRequestException("File type is not allowed");
        }
    }

    private String sanitizeFileName(String fileName) {
        String value = StringUtils.cleanPath(fileName == null ? "" : fileName);
        int slash = Math.max(value.lastIndexOf('/'), value.lastIndexOf('\\'));
        if (slash >= 0) {
            value = value.substring(slash + 1);
        }
        value = value.replaceAll("[\\p{Cntrl}]", "").replaceAll("[^A-Za-z0-9._ -]", "_").trim();
        if (value.isBlank() || value.equals(".") || value.equals("..")) {
            return "attachment";
        }
        return value.length() > 255 ? value.substring(value.length() - 255) : value;
    }
}
