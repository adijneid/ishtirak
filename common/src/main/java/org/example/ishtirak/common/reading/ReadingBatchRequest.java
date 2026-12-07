package org.example.ishtirak.common.reading;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.time.YearMonth;
import java.util.List;

/**
 * Body of POST /api/readings/batch (request): readings of one month, usually a whole zone.
 *
 * @param month   reading month, yyyy-MM; cannot be in the future
 * @param entries one entry per subscription; no entry may be null and every entry is validated too
 *                (@Valid); the values are then checked row by row by the server
 */
public record ReadingBatchRequest(
        @NotNull
        YearMonth month,
        @NotNull
        List<@NotNull @Valid ReadingEntry> entries
) {
}
