package org.example.ishtirak.common.billing;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

/**
 * Result of POST /api/billing/runs (response).
 *
 * @param month           the billed month (yyyy-MM)
 * @param created         number of invoices created by this run
 * @param skipped         readings that already had a non-voided invoice (e.g. a repeated run)
 * @param missingReadings active subscriptions with no reading for the month, so not billed
 * @param totalBilled     sum of the invoices created by this run, in LBP
 */
public record BillingRunResponse(
        YearMonth month,
        int created,
        int skipped,
        List<MissingReading> missingReadings,
        BigDecimal totalBilled
) {
}
