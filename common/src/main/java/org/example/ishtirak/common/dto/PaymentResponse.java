package org.example.ishtirak.common.dto;

import java.math.BigDecimal;

/**
 * Result of POST /api/invoices/{id}/payments (response).
 *
 * @param receiptNo  generated receipt number, e.g. RC202610-000123
 * @param newBalance what is still owed on the invoice after this payment, in LBP
 */
public record PaymentResponse(
        Integer paymentId,
        String receiptNo,
        BigDecimal newBalance
) {
}
