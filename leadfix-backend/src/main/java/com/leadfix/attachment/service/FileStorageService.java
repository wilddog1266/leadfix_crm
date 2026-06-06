package com.leadfix.attachment.service;

import com.leadfix.attachment.config.FileStorageProperties;
import com.leadfix.common.exception.BadRequestException;
import com.leadfix.common.exception.NotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import org.springframework.core.io.PathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class FileStorageService {

    private final Path rootDir;

    public FileStorageService(FileStorageProperties properties) {
        this.rootDir = Path.of(properties.getDir()).toAbsolutePath().normalize();
    }

    public StoredFile store(Long companyId, Long leadId, String originalFileName, MultipartFile file) {
        String storedFileName = UUID.randomUUID() + extension(originalFileName);
        Path relativePath = Path.of(String.valueOf(companyId), String.valueOf(leadId), storedFileName);
        Path targetPath = rootDir.resolve(relativePath).normalize();
        if (!targetPath.startsWith(rootDir)) {
            throw new BadRequestException("Invalid file path");
        }

        try {
            Files.createDirectories(targetPath.getParent());
            try (InputStream input = file.getInputStream()) {
                Files.copy(input, targetPath, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            throw new BadRequestException("File could not be stored");
        }

        return new StoredFile(storedFileName, relativePath.toString());
    }

    public Resource load(String storagePath) {
        Path filePath = rootDir.resolve(storagePath).normalize();
        if (!filePath.startsWith(rootDir) || !Files.exists(filePath) || !Files.isRegularFile(filePath)) {
            throw new NotFoundException("Attachment file not found");
        }
        return new PathResource(filePath);
    }

    public void delete(String storagePath) {
        Path filePath = rootDir.resolve(storagePath).normalize();
        if (!filePath.startsWith(rootDir)) {
            return;
        }
        try {
            Files.deleteIfExists(filePath);
        } catch (IOException ignored) {
            // The database record is the source of truth for the MVP; missing files are tolerated on delete.
        }
    }

    private String extension(String fileName) {
        int dot = fileName.lastIndexOf('.');
        if (dot < 0 || dot == fileName.length() - 1) {
            return "";
        }
        String value = fileName.substring(dot).toLowerCase();
        return value.length() > 16 ? "" : value;
    }

    public record StoredFile(String storedFileName, String storagePath) {
    }
}
