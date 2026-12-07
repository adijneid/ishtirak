package org.example.ishtirak.common.subscription;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/**
 * Body of PATCH /api/subscriptions/{id}/end (request).
 *
 * @param endDate last day of the subscription (yyyy-MM-dd); not before the start date or the last reading
 */
public record SubscriptionEndRequest(
        @NotNull
        LocalDate endDate
) {
}
