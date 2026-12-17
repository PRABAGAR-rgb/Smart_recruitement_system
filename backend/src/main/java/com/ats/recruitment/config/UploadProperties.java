package com.ats.recruitment.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for private resume file storage and upload validation.
 */
@ConfigurationProperties(prefix = "app.upload")
public class UploadProperties {

    private String dir = "uploads/resumes";
    private long maxSizeBytes = 5_242_880L;

    public String getDir() {
        return dir;
    }

    public void setDir(String dir) {
        this.dir = dir;
    }

    public long getMaxSizeBytes() {
        return maxSizeBytes;
    }

    public void setMaxSizeBytes(long maxSizeBytes) {
        this.maxSizeBytes = maxSizeBytes;
    }
}
