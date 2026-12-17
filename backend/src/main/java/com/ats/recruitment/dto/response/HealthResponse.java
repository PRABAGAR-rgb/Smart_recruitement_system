package com.ats.recruitment.dto.response;

/**
 * Payload returned by the Phase 1 health check endpoint.
 */
public record HealthResponse(
        String status,
        String application,
        String databaseStatus,
        String databaseProduct
) {
}
