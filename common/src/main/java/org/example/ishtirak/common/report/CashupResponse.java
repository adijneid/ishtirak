package org.example.ishtirak.common.report;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Daily cash-up, returned by GET /api/reports/cashup?date=yyyy-MM-dd (response): what each collector
 * received that day, so the operator can check the cash handed over against the receipts.
 *
 * @param date       the day reported (payments with paid_at on that date)
 * @param cash       total cash of the day, LBP
 * @param transfer   total transfers of the day, LBP
 * @param total      cash + transfer, LBP
 * @param payments   number of payments of the day
 * @param collectors one row per user who received payments, by name
 */
public record CashupResponse(
        LocalDate date,
        BigDecimal cash,
        BigDecimal transfer,
        BigDecimal total,
        long payments,
        List<CashupRow> collectors
) {
}
