package com.finops.platform.common;

import java.util.Collections;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

/**
 * Standardized server-side pagination envelope for high-volume list endpoints.
 */
public record PageResult<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages,
        boolean first,
        boolean last) {

    public static <T> PageResult<T> from(Page<T> springPage) {
        return new PageResult<>(
                springPage.getContent(),
                springPage.getNumber(),
                springPage.getSize(),
                springPage.getTotalElements(),
                springPage.getTotalPages(),
                springPage.isFirst(),
                springPage.isLast());
    }

    public static <T> PageResult<T> paginate(List<T> items, Pageable pageable) {
        if (items == null || items.isEmpty()) {
            return new PageResult<>(List.of(), pageable.getPageNumber(), pageable.getPageSize(), 0, 0, true, true);
        }
        int total = items.size();
        int pageSize = Math.max(1, pageable.getPageSize());
        int pageNumber = Math.max(0, pageable.getPageNumber());
        int fromIndex = pageNumber * pageSize;
        if (fromIndex >= total) {
            int totalPages = (int) Math.ceil((double) total / pageSize);
            return new PageResult<>(Collections.emptyList(), pageNumber, pageSize, total, totalPages, pageNumber == 0, true);
        }
        int toIndex = Math.min(fromIndex + pageSize, total);
        int totalPages = (int) Math.ceil((double) total / pageSize);
        return new PageResult<>(
                items.subList(fromIndex, toIndex),
                pageNumber,
                pageSize,
                total,
                totalPages,
                pageNumber == 0,
                pageNumber >= totalPages - 1);
    }
}
