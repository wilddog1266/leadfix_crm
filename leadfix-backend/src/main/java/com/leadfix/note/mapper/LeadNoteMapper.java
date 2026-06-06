package com.leadfix.note.mapper;

import com.leadfix.note.dto.LeadNoteResponse;
import com.leadfix.note.entity.LeadNote;
import org.springframework.stereotype.Component;

@Component
public class LeadNoteMapper {

    public LeadNoteResponse toResponse(LeadNote note) {
        return new LeadNoteResponse(
                note.getId(),
                note.getCompany().getId(),
                note.getLead().getId(),
                note.getAuthorUser() == null ? null : note.getAuthorUser().getId(),
                note.getContent(),
                note.getCreatedAt(),
                note.getUpdatedAt()
        );
    }
}
