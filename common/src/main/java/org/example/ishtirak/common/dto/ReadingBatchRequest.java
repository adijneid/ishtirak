package org.example.ishtirak.common.dto;

import jakarta.validation.constraints.NotNull;

import java.time.YearMonth;
import java.util.List;

/**
 * Body of POST /api/readings/batch (request): readings of one month, usually a whole zone.
 *
 * @param month   reading month, yyyy-MM; cannot be in the future
 * @param entries one entry per subscription; each row is validated on its own
 */
public record ReadingBatchRequest(
        @NotNull
        YearMonth month,
        @NotNull
        List<ReadingEntry> entries
) {
}
