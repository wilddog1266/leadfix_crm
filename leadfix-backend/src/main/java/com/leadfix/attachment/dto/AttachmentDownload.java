package com.leadfix.attachment.dto;

import org.springframework.core.io.Resource;

public record AttachmentDownload(
        Resource resource,
        String fileName,
        String contentType,
        long sizeBytes
) {
}
