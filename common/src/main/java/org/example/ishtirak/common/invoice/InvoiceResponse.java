package org.example.ishtirak.common.invoice;


import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.YearMonth;

/**
 * One invoice, returned by GET /api/invoices and POST /api/invoices/{id}/void (response).
 * Amounts are LBP; paid, balance and status are computed from the payments.
 *
 * @param id           id of the invoice, printed as the invoice number
 * @param subscriberId id of the subscriber who is billed
 * @param subscriber   subscriber full name
 * @param zone         zone name
 * @param month        billing month (yyyy-MM)
 * @param meterSerial  serial number of the meter the invoice is for
 * @param kwh          consumption of the month, in kWh with one decimal
 * @param amountDue    amount of the invoice
 * @param paid         sum of the payments so far
 * @param balance      amountDue - paid (0 for a void invoice)
 * @param status       UNPAID, PARTIAL, PAID or VOID
 * @param issuedAt     when the billing run created the invoice
 * @param voidReason   why the invoice was voided; null unless status is VOID
 */
public record InvoiceResponse(
        Integer id,
        Integer subscriberId,
        String subscriber,
        String zone,
        YearMonth month,
        String meterSerial,
        BigDecimal kwh,
        BigDecimal amountDue,
        BigDecimal paid,
        BigDecimal balance,
        InvoiceStatus status,
        LocalDateTime issuedAt,
        String voidReason
) {
}
