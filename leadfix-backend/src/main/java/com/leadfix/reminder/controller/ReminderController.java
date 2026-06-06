package com.leadfix.reminder.controller;

import com.leadfix.common.response.ApiResponse;
import com.leadfix.common.response.PageResponse;
import com.leadfix.common.security.SecurityUtils;
import com.leadfix.reminder.dto.ReminderCreateRequest;
import com.leadfix.reminder.dto.ReminderResponse;
import com.leadfix.reminder.dto.ReminderStatusUpdateRequest;
import com.leadfix.reminder.dto.ReminderUpdateRequest;
import com.leadfix.reminder.entity.ReminderStatus;
import com.leadfix.reminder.service.ReminderService;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reminders")
public class ReminderController {

    private final ReminderService reminderService;

    public ReminderController(ReminderService reminderService) {
        this.reminderService = reminderService;
    }

    @PostMapping
    public ApiResponse<ReminderResponse> create(@Valid @RequestBody ReminderCreateRequest request) {
        return ApiResponse.ok(reminderService.create(SecurityUtils.currentUser(), request), "Reminder created");
    }

    @GetMapping
    public ApiResponse<PageResponse<ReminderResponse>> list(
            @RequestParam(required = false) ReminderStatus status,
            @RequestParam(required = false) Long leadId,
            @RequestParam(required = false) Long clientId,
            @RequestParam(required = false) Long assignedToUserId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant dueFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant dueTo,
            @RequestParam(required = false) Boolean overdue,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "dueAt,asc") String sort
    ) {
        return ApiResponse.ok(reminderService.list(
                SecurityUtils.currentUser(),
                status,
                leadId,
                clientId,
                assignedToUserId,
                dueFrom,
                dueTo,
                overdue,
                page,
                size,
                sort
        ));
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> export(
            @RequestParam(required = false) ReminderStatus status,
            @RequestParam(required = false) Long leadId,
            @RequestParam(required = false) Long clientId,
            @RequestParam(required = false) Long assignedToUserId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant dueFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant dueTo,
            @RequestParam(required = false) Boolean overdue,
            @RequestParam(defaultValue = "dueAt,asc") String sort
    ) {
        byte[] csv = reminderService.exportCsv(
                SecurityUtils.currentUser(),
                status,
                leadId,
                clientId,
                assignedToUserId,
                dueFrom,
                dueTo,
                overdue,
                sort
        );
        return csvAttachment("leadfix-reminders.csv", csv);
    }

    @GetMapping("/{id}")
    public ApiResponse<ReminderResponse> get(@PathVariable Long id) {
        return ApiResponse.ok(reminderService.get(SecurityUtils.currentUser(), id));
    }

    @PutMapping("/{id}")
    public ApiResponse<ReminderResponse> update(@PathVariable Long id, @Valid @RequestBody ReminderUpdateRequest request) {
        return ApiResponse.ok(reminderService.update(SecurityUtils.currentUser(), id, request), "Reminder updated");
    }

    @PatchMapping("/{id}/status")
    public ApiResponse<ReminderResponse> updateStatus(@PathVariable Long id, @Valid @RequestBody ReminderStatusUpdateRequest request) {
        return ApiResponse.ok(reminderService.updateStatus(SecurityUtils.currentUser(), id, request.status()), "Reminder status updated");
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        reminderService.delete(SecurityUtils.currentUser(), id);
        return ApiResponse.ok(null, "Reminder deleted");
    }

    private ResponseEntity<byte[]> csvAttachment(String filename, byte[] csv) {
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filename).build().toString())
                .body(csv);
    }
}
