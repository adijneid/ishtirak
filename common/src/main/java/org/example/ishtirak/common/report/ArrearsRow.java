package org.example.ishtirak.common.report;

import java.math.BigDecimal;

/**
 * One row of the arrears report, GET /api/reports/arrears (response).
 *
 * @param subscriberId   id of the subscriber who owes money
 * @param subscriber     subscriber full name
 * @param phone          phone number of the subscriber, to call about the debt
 * @param zone           zone name
 * @param unpaidInvoices number of non-voided invoices not fully paid
 * @param balance        total still owed, in LBP
 */
public record ArrearsRow(
        Integer subscriberId,
        String subscriber,
        String phone,
        String zone,
        long unpaidInvoices,
        BigDecimal balance
) {
}
