package com.leadfix.attachment.controller;

import com.leadfix.attachment.dto.AttachmentDownload;
import com.leadfix.attachment.dto.LeadAttachmentResponse;
import com.leadfix.attachment.service.LeadAttachmentService;
import com.leadfix.common.response.ApiResponse;
import com.leadfix.common.security.SecurityUtils;
import java.util.List;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/leads/{leadId}/attachments")
public class LeadAttachmentController {

    private final LeadAttachmentService attachmentService;

    public LeadAttachmentController(LeadAttachmentService attachmentService) {
        this.attachmentService = attachmentService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<LeadAttachmentResponse> upload(@PathVariable Long leadId, @RequestParam("file") MultipartFile file) {
        return ApiResponse.ok(attachmentService.upload(SecurityUtils.currentUser(), leadId, file), "Attachment uploaded");
    }

    @GetMapping
    public ApiResponse<List<LeadAttachmentResponse>> list(@PathVariable Long leadId) {
        return ApiResponse.ok(attachmentService.list(SecurityUtils.currentUser(), leadId));
    }

    @GetMapping("/{attachmentId}/download")
    public ResponseEntity<Resource> download(@PathVariable Long leadId, @PathVariable Long attachmentId) {
        AttachmentDownload attachment = attachmentService.download(SecurityUtils.currentUser(), leadId, attachmentId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(attachment.contentType()))
                .contentLength(attachment.sizeBytes())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(attachment.fileName())
                        .build()
                        .toString())
                .body(attachment.resource());
    }

    @DeleteMapping("/{attachmentId}")
    public ApiResponse<Void> delete(@PathVariable Long leadId, @PathVariable Long attachmentId) {
        attachmentService.delete(SecurityUtils.currentUser(), leadId, attachmentId);
        return ApiResponse.ok(null, "Attachment deleted");
    }
}
