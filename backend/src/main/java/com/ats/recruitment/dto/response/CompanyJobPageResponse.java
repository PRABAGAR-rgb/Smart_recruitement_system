package com.ats.recruitment.dto.response;

import java.util.List;

/**
 * Paginated job listing response for Company Admin job management.
 */
public record CompanyJobPageResponse(
        List<JobResponse> items,
        int page,
        int size,
        long totalItems,
        int totalPages
) {
}
