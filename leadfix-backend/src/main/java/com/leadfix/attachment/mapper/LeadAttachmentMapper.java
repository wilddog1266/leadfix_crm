package com.leadfix.attachment.mapper;

import com.leadfix.attachment.dto.LeadAttachmentResponse;
import com.leadfix.attachment.entity.LeadAttachment;
import org.springframework.stereotype.Component;

@Component
public class LeadAttachmentMapper {

    public LeadAttachmentResponse toResponse(LeadAttachment attachment) {
        return new LeadAttachmentResponse(
                attachment.getId(),
                attachment.getLead().getId(),
                attachment.getOriginalFileName(),
                attachment.getContentType(),
                attachment.getSizeBytes(),
                attachment.getCreatedAt(),
                attachment.getUploadedByUser().getFullName(),
                attachment.getUploadedByUser().getEmail()
        );
    }
}
