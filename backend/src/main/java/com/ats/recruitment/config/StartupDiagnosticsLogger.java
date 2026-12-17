package com.ats.recruitment.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Arrays;

/**
 * Logs non-sensitive startup diagnostics (active profiles, database reachability,
 * private resume storage readiness, and CORS/bootstrap posture) without printing credentials.
 */
@Component
public class StartupDiagnosticsLogger {

    private static final Logger log = LoggerFactory.getLogger(StartupDiagnosticsLogger.class);

    private final Environment environment;
    private final DataSource dataSource;
    private final UploadProperties uploadProperties;
    private final BootstrapAdminProperties bootstrapAdminProperties;

    @Value("${app.cors.allowed-origins:}")
    private String allowedOriginsRaw;

    public StartupDiagnosticsLogger(
            Environment environment,
            DataSource dataSource,
            UploadProperties uploadProperties,
            BootstrapAdminProperties bootstrapAdminProperties
    ) {
        this.environment = environment;
        this.dataSource = dataSource;
        this.uploadProperties = uploadProperties;
        this.bootstrapAdminProperties = bootstrapAdminProperties;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        String[] activeProfiles = environment.getActiveProfiles();
        String profilesLabel = activeProfiles.length == 0 ? "default" : String.join(",", activeProfiles);

        long corsOriginCount = Arrays.stream(allowedOriginsRaw.split(","))
            .map(origin -> origin.trim())
                .filter(s -> !s.isEmpty())
                .count();

        boolean storageWritable = false;
        try {
            Path uploadPath = Path.of(uploadProperties.getDir()).toAbsolutePath().normalize();
            Files.createDirectories(uploadPath);
            storageWritable = Files.isWritable(uploadPath);
        } catch (IOException | RuntimeException ex) {
            log.warn("Resume upload storage directory check failed ({}). Verify APP_UPLOAD_DIR permissions.",
                    ex.getClass().getSimpleName());
        }

        String dbProduct = "Unknown";
        boolean dbConnected = false;
        try (Connection conn = dataSource.getConnection()) {
            dbConnected = conn.isValid(2);
            dbProduct = conn.getMetaData().getDatabaseProductName();
        } catch (SQLException ex) {
            log.error("Database connectivity check failed during startup (SQLState={}). Verify DB_URL, DB_USERNAME, and DB_PASSWORD.",
                    ex.getSQLState());
        }

        String mailHost = environment.getProperty("spring.mail.host", "unset");
        String mailPort = environment.getProperty("spring.mail.port", "unset");
        String mailUser = environment.getProperty("spring.mail.username", "");
        String mailPass = environment.getProperty("spring.mail.password", "");
        String mailProvider = environment.getProperty("app.mail.provider", "smtp");
        boolean mailEnabled = Boolean.parseBoolean(environment.getProperty("app.mail.enabled", "false"));

        log.info(
                "Smart Recruitment ATS ready | profiles={} | dbConnected={} ({}) | uploadStorageWritable={} | maxUploadBytes={} | corsOriginCount={} | adminBootstrapEnabled={} | mailEnabled={} | mailProvider={} | mailHost={}:{} | mailUser='{}' | mailPasswordLen={}",
                profilesLabel,
                dbConnected,
                dbProduct,
                storageWritable,
                uploadProperties.getMaxSizeBytes(),
                corsOriginCount,
                bootstrapAdminProperties.isEnabled(),
                mailEnabled,
                mailProvider,
                mailHost,
                mailPort,
                mailUser,
                mailPass.length()
        );
    }
}
