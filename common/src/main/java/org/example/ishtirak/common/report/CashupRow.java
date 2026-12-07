package org.example.ishtirak.common.report;

import java.math.BigDecimal;

/**
 * One collector's line in the daily cash-up (part of CashupResponse).
 *
 * @param userId       the app_user who received the payments
 * @param collector    that user's full name
 * @param cash         total received in cash, LBP: the money the collector must hand over
 * @param transfer     total received by transfer, LBP (already in the bank)
 * @param total        cash + transfer, LBP
 * @param payments     number of payments recorded
 * @param firstReceipt lowest receipt number of the day, e.g. RC202611-000001
 * @param lastReceipt  highest receipt number of the day
 */
public record CashupRow(
        Integer userId,
        String collector,
        BigDecimal cash,
        BigDecimal transfer,
        BigDecimal total,
        long payments,
        String firstReceipt,
        String lastReceipt
) {
}
