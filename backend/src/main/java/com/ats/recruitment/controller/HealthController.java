package com.ats.recruitment.controller;

import com.ats.recruitment.config.UploadProperties;
import com.ats.recruitment.dto.response.ApiResponse;
import com.ats.recruitment.dto.response.HealthResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Exposes public health, liveness, and readiness endpoints without leaking credentials or paths.
 */
@RestController
@RequestMapping("/api/v1/health")
public class HealthController {

    private final DataSource dataSource;
    private final UploadProperties uploadProperties;

    public HealthController(DataSource dataSource, UploadProperties uploadProperties) {
        this.dataSource = dataSource;
        this.uploadProperties = uploadProperties;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<HealthResponse>> checkHealth() {
        try (Connection connection = dataSource.getConnection()) {
            boolean valid = connection.isValid(2);
            String product = connection.getMetaData().getDatabaseProductName();
            HealthResponse payload = new HealthResponse(
                    valid ? "UP" : "DEGRADED",
                    "Smart Recruitment ATS",
                    valid ? "CONNECTED" : "UNAVAILABLE",
                    product
            );
            HttpStatus status = valid ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE;
            return ResponseEntity.status(status)
                    .body(ApiResponse.ok("Service health check completed", payload));
        } catch (SQLException ex) {
            HealthResponse payload = new HealthResponse(
                    "DEGRADED",
                    "Smart Recruitment ATS",
                    "DISCONNECTED",
                    "Unavailable"
            );
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(ApiResponse.fail("Database connection failed", payload));
        }
    }

    @GetMapping("/live")
    public ResponseEntity<ApiResponse<Map<String, String>>> liveness() {
        return ResponseEntity.ok(ApiResponse.ok(
                "Service process is alive",
                Map.of("status", "UP", "application", "Smart Recruitment ATS")
        ));
    }

    @GetMapping("/ready")
    public ResponseEntity<ApiResponse<Map<String, String>>> readiness() {
        boolean dbReady = false;
        String dbState = "DISCONNECTED";
        try (Connection connection = dataSource.getConnection()) {
            dbReady = connection.isValid(2);
            dbState = dbReady ? "CONNECTED" : "UNAVAILABLE";
        } catch (SQLException ex) {
            dbState = "DISCONNECTED";
        }

        boolean storageReady = isUploadDirectoryWritable();
        String storageState = storageReady ? "WRITABLE" : "UNAVAILABLE";

        boolean overallReady = dbReady && storageReady;
        Map<String, String> details = new LinkedHashMap<>();
        details.put("status", overallReady ? "UP" : "DEGRADED");
        details.put("database", dbState);
        details.put("storage", storageState);

        return ResponseEntity.status(overallReady ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE)
                .body(overallReady
                        ? ApiResponse.ok("Service is ready to accept traffic", details)
                        : ApiResponse.fail("Service dependencies are not ready", details));
    }

    private boolean isUploadDirectoryWritable() {
        try {
            Path dir = Path.of(uploadProperties.getDir()).toAbsolutePath().normalize();
            Files.createDirectories(dir);
            return Files.isDirectory(dir) && Files.isWritable(dir);
        } catch (IOException | RuntimeException ex) {
            return false;
        }
    }
}
