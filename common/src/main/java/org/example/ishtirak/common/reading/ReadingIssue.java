package org.example.ishtirak.common.reading;

/**
 * A rejected row or a non-blocking warning in a reading batch.
 *
 * @param subscriptionId id of the subscription of the row
 * @param code           reason code: VALIDATION_ERROR, NOT_FOUND, INACTIVE, READING_BELOW_PREVIOUS,
 *                       READING_ABOVE_NEXT or READING_LOCKED for a rejected row; HIGH_CONSUMPTION for a warning
 * @param message        sentence that explains the issue to the user
 */
public record ReadingIssue(
        Integer subscriptionId,
        String code,
        String message
) {
}
