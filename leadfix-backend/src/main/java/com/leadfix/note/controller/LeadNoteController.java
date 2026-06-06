package com.leadfix.note.controller;

import com.leadfix.common.response.ApiResponse;
import com.leadfix.common.security.SecurityUtils;
import com.leadfix.note.dto.LeadNoteRequest;
import com.leadfix.note.dto.LeadNoteResponse;
import com.leadfix.note.service.LeadNoteService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/leads/{leadId}/notes")
public class LeadNoteController {

    private final LeadNoteService noteService;

    public LeadNoteController(LeadNoteService noteService) {
        this.noteService = noteService;
    }

    @PostMapping
    public ApiResponse<LeadNoteResponse> create(@PathVariable Long leadId, @Valid @RequestBody LeadNoteRequest request) {
        return ApiResponse.ok(noteService.create(SecurityUtils.currentUser(), leadId, request), "Note created");
    }

    @GetMapping
    public ApiResponse<List<LeadNoteResponse>> list(@PathVariable Long leadId) {
        return ApiResponse.ok(noteService.list(SecurityUtils.currentUser(), leadId));
    }

    @GetMapping("/{noteId}")
    public ApiResponse<LeadNoteResponse> get(@PathVariable Long leadId, @PathVariable Long noteId) {
        return ApiResponse.ok(noteService.get(SecurityUtils.currentUser(), leadId, noteId));
    }

    @PutMapping("/{noteId}")
    public ApiResponse<LeadNoteResponse> update(
            @PathVariable Long leadId,
            @PathVariable Long noteId,
            @Valid @RequestBody LeadNoteRequest request
    ) {
        return ApiResponse.ok(noteService.update(SecurityUtils.currentUser(), leadId, noteId, request), "Note updated");
    }

    @DeleteMapping("/{noteId}")
    public ApiResponse<Void> delete(@PathVariable Long leadId, @PathVariable Long noteId) {
        noteService.delete(SecurityUtils.currentUser(), leadId, noteId);
        return ApiResponse.ok(null, "Note deleted");
    }
}
