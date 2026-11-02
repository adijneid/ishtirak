package org.example.ishtirak.common.dto;

import java.util.List;

/**
 * One page of a list, returned by GET /api/subscribers (response).
 *
 * @param <T>           type of the items
 * @param content       the items of this page
 * @param page          page number, starting at 0
 * @param size          requested page size
 * @param totalElements number of items over all pages
 * @param totalPages    number of pages
 */
public record PageResponse<T>(
        List<T> content,
        int page,
        int size,
        long totalElements,
        int totalPages
) {
}
