package com.ats.recruitment.dto.response;

import java.util.List;

/**
 * Generic paginated response payload for list endpoints.
 */
public record PageResponse<T>(
        List<T> items,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
    public static <T> PageResponse<T> of(List<T> allItems, int page, int size) {
        int safeSize = Math.max(1, Math.min(size, 100));
        int totalElements = allItems.size();
        int totalPages = totalElements == 0 ? 1 : (int) Math.ceil((double) totalElements / safeSize);
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        int fromIndex = safePage * safeSize;
        int toIndex = Math.min(fromIndex + safeSize, totalElements);
        List<T> slice = fromIndex >= totalElements ? List.of() : allItems.subList(fromIndex, toIndex);
        return new PageResponse<>(slice, safePage, safeSize, totalElements, totalPages);
    }
}
