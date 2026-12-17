package com.ats.recruitment.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;

/**
 * Ensures MySQL schema compatibility adjustments that Hibernate ddl-auto=update skips
 * (nullable recruiter_id and extended JobStatus ENUM values) are applied idempotently.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class SchemaCompatibilityInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SchemaCompatibilityInitializer.class);

    private final DataSource dataSource;
    private final JdbcTemplate jdbcTemplate;

    public SchemaCompatibilityInitializer(DataSource dataSource, JdbcTemplate jdbcTemplate) {
        this.dataSource = dataSource;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        try (Connection connection = dataSource.getConnection()) {
            DatabaseMetaData metaData = connection.getMetaData();
            String url = metaData.getURL();
            if (url == null || !url.toLowerCase().contains(":mysql:")) {
                return;
            }
        } catch (Exception ex) {
            log.warn("Skipping MySQL schema compatibility check: {}", ex.getMessage());
            return;
        }

        try {
            jdbcTemplate.execute(
                    "ALTER TABLE jobs "
                            + "MODIFY COLUMN recruiter_id BIGINT NULL, "
                            + "MODIFY COLUMN status ENUM('DRAFT', 'PENDING_APPROVAL', 'CHANGES_REQUESTED', 'OPEN', 'PAUSED', 'FILLED', 'CLOSED', 'ARCHIVED') NOT NULL DEFAULT 'OPEN'"
            );
            jdbcTemplate.update("UPDATE jobs SET currency = 'USD' WHERE currency IS NULL OR currency = ''");
            jdbcTemplate.update("UPDATE jobs SET vacancies = 1 WHERE vacancies IS NULL OR vacancies < 1");
            jdbcTemplate.update("UPDATE jobs SET published_at = created_at WHERE status = 'OPEN' AND published_at IS NULL");
            log.info("Verified MySQL jobs schema compatibility (nullable recruiter_id, PAUSED status enum, defaults).");
        } catch (Exception ex) {
            log.warn("MySQL jobs schema compatibility update encountered an issue: {}", ex.getMessage());
        }
    }
}
