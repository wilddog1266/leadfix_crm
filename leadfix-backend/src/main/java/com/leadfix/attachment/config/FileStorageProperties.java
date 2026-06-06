package com.leadfix.attachment.config;

import java.util.LinkedHashSet;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.file-storage")
public class FileStorageProperties {

    private String dir = "./uploads";
    private long maxSizeMb = 10;
    private Set<String> allowedTypes = new LinkedHashSet<>(Set.of(
            "image/jpeg",
            "image/png",
            "image/webp",
            "application/pdf"
    ));

    public String getDir() {
        return dir;
    }

    public void setDir(String dir) {
        this.dir = dir;
    }

    public long getMaxSizeMb() {
        return maxSizeMb;
    }

    public void setMaxSizeMb(long maxSizeMb) {
        this.maxSizeMb = maxSizeMb;
    }

    public Set<String> getAllowedTypes() {
        return allowedTypes;
    }

    public void setAllowedTypes(Set<String> allowedTypes) {
        this.allowedTypes = allowedTypes;
    }

    public long maxSizeBytes() {
        return maxSizeMb * 1024 * 1024;
    }
}
