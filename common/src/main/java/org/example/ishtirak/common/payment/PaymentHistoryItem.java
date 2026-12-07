package org.example.ishtirak.common.payment;


import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * One payment of an invoice, returned by GET /api/invoices/{id}/payments (response).
 *
 * @param paymentId  id of the payment
 * @param invoiceId  id of the invoice that was paid
 * @param receiptNo  receipt number, e.g. RC202610-000123
 * @param amount     amount paid, in LBP
 * @param method     CASH or TRANSFER
 * @param paidAt     when the payment was recorded
 * @param receivedBy full name of the user who received the payment
 */
public record PaymentHistoryItem(
        Integer paymentId,
        Integer invoiceId,
        String receiptNo,
        BigDecimal amount,
        PaymentMethod method,
        LocalDateTime paidAt,
        String receivedBy
) {
}
