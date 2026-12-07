package org.example.ishtirak.common.reading;

import java.util.List;

/**
 * Result of POST /api/readings/batch (response).
 *
 * @param saved    number of readings saved (new or changed)
 * @param rejected rows that were not saved, with the reason code
 * @param warnings saved rows worth checking, e.g. HIGH_CONSUMPTION
 */
public record ReadingBatchResponse(
        int saved,
        List<ReadingIssue> rejected,
        List<ReadingIssue> warnings
) {
}
