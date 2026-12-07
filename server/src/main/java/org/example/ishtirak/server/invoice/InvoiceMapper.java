package org.example.ishtirak.server.invoice;

import org.example.ishtirak.common.invoice.InvoiceResponse;
import org.example.ishtirak.common.invoice.InvoiceStatus;
import org.example.ishtirak.server.reading.MeterReading;
import org.example.ishtirak.server.subscriber.Subscriber;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.YearMonth;

/**
 * Converts an Invoice entity (with its reading, subscription, subscriber and zone) into the
 * InvoiceResponse DTO of the common module. Used by InvoiceService.
 */
@Component
public class InvoiceMapper {
    /**
     * Converts an invoice into its response DTO.
     * paid comes from the payment table: totals and status are computed, never stored.
     *
     * @param invoice the invoice, with its reading, subscription, subscriber and zone reachable
     * @param paid    total of the payments recorded on the invoice, in LBP
     * @return the DTO with the paid amount, the balance (0 for a void invoice) and the status
     */
    public InvoiceResponse toResponse(Invoice invoice, BigDecimal paid) {
        MeterReading reading = invoice.getReading();
        Subscriber subscriber = reading.getSubscription().getSubscriber();
        BigDecimal balance = invoice.isVoided() ? BigDecimal.ZERO : invoice.getAmountDue().subtract(paid);
        return new InvoiceResponse(
                invoice.getId(),
                subscriber.getId(),
                subscriber.getFullName(),
                subscriber.getZone().getName(),
                YearMonth.from(reading.getBillingMonth()),
                reading.getSubscription().getMeterSerial(),
                invoice.getConsumptionKwh(),
                invoice.getAmountDue(),
                paid,
                balance,
                statusOf(invoice, paid),
                invoice.getIssuedAt(),
                invoice.getVoidReason()
        );
    }

    /**
     * VOID if voided, PAID once the payments reach the amount due, PARTIAL if something is paid, else UNPAID.
     *
     * @param invoice the invoice
     * @param paid    total of the payments recorded on the invoice, in LBP
     * @return the computed status of the invoice
     */
    public static InvoiceStatus statusOf(Invoice invoice, BigDecimal paid) {
        if (invoice.isVoided()) {
            return InvoiceStatus.VOID;
        }
        if (paid.compareTo(invoice.getAmountDue()) >= 0) {
            return InvoiceStatus.PAID;
        }
        return paid.signum() > 0 ? InvoiceStatus.PARTIAL : InvoiceStatus.UNPAID;
    }
}
