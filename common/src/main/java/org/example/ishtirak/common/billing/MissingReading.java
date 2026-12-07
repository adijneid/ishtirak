package org.example.ishtirak.common.billing;

/**
 * An active subscription with no reading for the billed month; listed in BillingRunResponse
 * (POST /api/billing/runs, response).
 *
 * @param subscriptionId id of the subscription that has no reading
 * @param subscriber     subscriber full name
 * @param meterSerial    serial number of the meter to read
 * @param zone           zone name
 */
public record MissingReading(
        Integer subscriptionId,
        String subscriber,
        String meterSerial,
        String zone
) {
}
