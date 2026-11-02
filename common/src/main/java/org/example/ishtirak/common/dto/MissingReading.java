package org.example.ishtirak.common.dto;

/**
 * An active subscription with no reading for the billed month; listed in BillingRunResponse
 * (POST /api/billing/runs, response).
 *
 * @param subscriber subscriber full name
 * @param zone       zone name
 */
public record MissingReading(
        Integer subscriptionId,
        String subscriber,
        String meterSerial,
        String zone
) {
}
