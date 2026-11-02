package org.example.ishtirak.common.dto;

import org.example.ishtirak.common.model.InvoiceStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.YearMonth;

/**
 * One invoice, returned by GET /api/invoices and POST /api/invoices/{id}/void (response).
 * Amounts are LBP; paid, balance and status are computed from the payments.
 *
 * @param subscriber subscriber full name
 * @param zone       zone name
 * @param month      billing month (yyyy-MM)
 * @param kwh        consumption of the month, in kWh
 * @param amountDue  amount of the invoice
 * @param paid       sum of the payments so far
 * @param balance    amountDue - paid (0 for a void invoice)
 * @param voidReason why the invoice was voided; null unless status is VOID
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
