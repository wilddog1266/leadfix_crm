package com.leadfix.lead.controller;

import com.leadfix.common.response.ApiResponse;
import com.leadfix.common.response.PageResponse;
import com.leadfix.common.security.SecurityUtils;
import com.leadfix.lead.dto.LeadCreateRequest;
import com.leadfix.lead.dto.LeadPublicLinkResponse;
import com.leadfix.lead.dto.LeadResponse;
import com.leadfix.lead.dto.LeadStatusUpdateRequest;
import com.leadfix.lead.dto.LeadUpdateRequest;
import com.leadfix.lead.entity.LeadStatus;
import com.leadfix.lead.service.LeadService;
import jakarta.validation.Valid;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.format.annotation.DateTimeFormat;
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
@RequestMapping("/api/leads")
public class LeadController {

    private final LeadService leadService;

    public LeadController(LeadService leadService) {
        this.leadService = leadService;
    }

    @PostMapping
    public ApiResponse<LeadResponse> create(@Valid @RequestBody LeadCreateRequest request) {
        return ApiResponse.ok(leadService.create(SecurityUtils.currentUser(), request), "Lead created");
    }

    @GetMapping
    public ApiResponse<PageResponse<LeadResponse>> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) LeadStatus status,
            @RequestParam(required = false) Long clientId,
            @RequestParam(required = false) Long assignedToUserId,
            @RequestParam(required = false) String source,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate createdFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate createdTo,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt,desc") String sort
    ) {
        return ApiResponse.ok(leadService.list(
                SecurityUtils.currentUser(),
                search,
                status,
                clientId,
                assignedToUserId,
                source,
                createdFrom,
                createdTo,
                page,
                size,
                sort
        ));
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> export(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) LeadStatus status,
            @RequestParam(required = false) Long clientId,
            @RequestParam(required = false) Long assignedToUserId,
            @RequestParam(required = false) String source,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate createdFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate createdTo,
            @RequestParam(defaultValue = "createdAt,desc") String sort
    ) {
        byte[] csv = leadService.exportCsv(
                SecurityUtils.currentUser(),
                search,
                status,
                clientId,
                assignedToUserId,
                source,
                createdFrom,
                createdTo,
                sort
        );
        return csvAttachment("leadfix-leads.csv", csv);
    }

    @GetMapping("/{id}")
    public ApiResponse<LeadResponse> get(@PathVariable Long id) {
        return ApiResponse.ok(leadService.get(SecurityUtils.currentUser(), id));
    }

    @GetMapping("/{id}/public-link")
    public ApiResponse<LeadPublicLinkResponse> getPublicLink(@PathVariable Long id) {
        return ApiResponse.ok(leadService.getPublicLink(SecurityUtils.currentUser(), id));
    }

    @PutMapping("/{id}")
    public ApiResponse<LeadResponse> update(@PathVariable Long id, @Valid @RequestBody LeadUpdateRequest request) {
        return ApiResponse.ok(leadService.update(SecurityUtils.currentUser(), id, request), "Lead updated");
    }

    @PatchMapping("/{id}/status")
    public ApiResponse<LeadResponse> updateStatus(@PathVariable Long id, @Valid @RequestBody LeadStatusUpdateRequest request) {
        return ApiResponse.ok(leadService.updateStatus(SecurityUtils.currentUser(), id, request.status()), "Lead status updated");
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        leadService.delete(SecurityUtils.currentUser(), id);
        return ApiResponse.ok(null, "Lead deleted");
    }

    private ResponseEntity<byte[]> csvAttachment(String filename, byte[] csv) {
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filename).build().toString())
                .body(csv);
    }
}
