package org.example.ishtirak.common.report;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.List;

/**
 * Result of GET /api/reports/dashboard (response). Amounts are LBP.
 *
 * @param month           the reported month (yyyy-MM)
 * @param billed          total of the non-voided invoices of the month
 * @param collected       payments received on those invoices
 * @param outstanding     billed - collected
 * @param collectionRate  collected / billed in percent, one decimal (0 when nothing is billed)
 * @param missingReadings active subscriptions that still have no reading for the month
 * @param zones           the same totals per zone
 */
public record DashboardResponse(
        YearMonth month,
        BigDecimal billed,
        BigDecimal collected,
        BigDecimal outstanding,
        BigDecimal collectionRate,
        long missingReadings,
        List<ZoneCollection> zones
) {
}
