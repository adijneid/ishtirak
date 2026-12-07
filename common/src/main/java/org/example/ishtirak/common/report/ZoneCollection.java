package org.example.ishtirak.common.report;

import java.math.BigDecimal;

/**
 * Billed and collected totals of one zone for a month; part of DashboardResponse
 * (GET /api/reports/dashboard, response).
 *
 * @param zoneId    id of the zone
 * @param zone      zone name
 * @param billed    non-voided invoices of the month, in LBP
 * @param collected payments on those invoices, in LBP
 */
public record ZoneCollection(
        Integer zoneId,
        String zone,
        BigDecimal billed,
        BigDecimal collected
) {
}
