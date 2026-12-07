package org.example.ishtirak.common.reading;

import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/**
 * One row of a batch. A row without a subscription id cannot belong to any meter, so it fails Bean
 * Validation and the whole request is answered with 400. The value is checked row by row on the
 * server (see ReadingService), so one wrong reading does not stop the others from being saved.
 *
 * @param subscriptionId id of the subscription (meter) that was read; required
 * @param value          value shown by the meter, in kWh with at most one decimal; not below the previous reading
 */
public record ReadingEntry(
        @NotNull
        Integer subscriptionId,
        BigDecimal value
) {
}
