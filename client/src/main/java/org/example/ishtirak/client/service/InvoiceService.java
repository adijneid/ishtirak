package org.example.ishtirak.client.service;

import org.example.ishtirak.client.api.ApiClient;
import org.example.ishtirak.client.api.ApiException;
import org.example.ishtirak.client.api.GrpcClient;
import org.example.ishtirak.client.util.Format;
import org.example.ishtirak.client.util.WhatsApp;
import org.example.ishtirak.common.invoice.InvoiceResponse;
import org.example.ishtirak.common.invoice.InvoiceStatus;
import org.example.ishtirak.common.payment.PaymentHistoryItem;

import java.util.List;

/** Invoices of a subscriber and their payment history (the history comes over gRPC). */
public class InvoiceService {
    /** Longest reason the server accepts when an invoice is voided. */
    public static final int MAX_REASON_LENGTH = 200;

    private final ApiClient rest;
    private final GrpcClient grpc;

    /**
     * Creates the service. Called once, by {@link Services}.
     *
     * @param rest REST client used for the invoices
     * @param grpc gRPC client used for the payment history
     */
    public InvoiceService(ApiClient rest, GrpcClient grpc) {
        this.rest = rest;
        this.grpc = grpc;
    }

    /**
     * Loads the invoices of one subscriber, whatever their status.
     *
     * @param subscriberId subscriber whose invoices are wanted
     * @return all invoices of the subscriber, newest first
     * @throws ApiException if the server refuses the call or cannot be reached
     */
    public List<InvoiceResponse> ofSubscriber(int subscriberId) {
        return rest.getInvoices(null, subscriberId, null);
    }

    /**
     * Loads the invoices of one subscriber and keeps the open ones, for the payment counter.
     *
     * @param subscriberId subscriber at the payment counter
     * @return the invoices that can still receive a payment (unpaid or partly paid)
     * @throws ApiException if the server refuses the call or cannot be reached
     */
    public List<InvoiceResponse> openOfSubscriber(int subscriberId) {
        return ofSubscriber(subscriberId).stream()
                .filter(invoice -> invoice.status() == InvoiceStatus.UNPAID || invoice.status() == InvoiceStatus.PARTIAL)
                .toList();
    }

    /**
     * Loads the payment history of one invoice over gRPC.
     *
     * @param invoiceId invoice whose payments are wanted
     * @return the payments recorded on it, oldest first
     * @throws ApiException 404 NOT_FOUND, or the server cannot be reached
     */
    public List<PaymentHistoryItem> payments(int invoiceId) {
        return grpc.getPayments(invoiceId);
    }

    /**
     * Writes the message that tells a subscriber about one bill: month, meter, consumption, amount,
     * and what is still owed.
     *
     * @param invoice the bill to describe; must not be void
     * @return the message, several short lines, ready to send by WhatsApp
     */
    public static String billMessage(InvoiceResponse invoice) {
        StringBuilder text = new StringBuilder();
        text.append("Hello ").append(invoice.subscriber()).append(",\n")
                .append("Your generator bill for ").append(Format.month(invoice.month()))
                .append(" (meter ").append(invoice.meterSerial()).append("):\n")
                .append("Consumption: ").append(Format.kwh(invoice.kwh())).append(" kWh\n")
                .append("Amount due: ").append(Format.lbp(invoice.amountDue())).append("\n");
        if (invoice.status() == InvoiceStatus.PAID) {
            text.append("This bill is paid in full. Thank you.");
        } else {
            if (invoice.paid().signum() > 0) {
                text.append("Paid so far: ").append(Format.lbp(invoice.paid())).append("\n");
            }
            text.append("Still to pay: ").append(Format.lbp(invoice.balance())).append("\n")
                    .append("Thank you.");
        }
        return text.toString();
    }

    /**
     * Builds the WhatsApp link that opens a chat with the subscriber, with the bill already typed.
     *
     * @param invoice the bill to send; must not be void
     * @param phone   phone number of the subscriber
     * @return the wa.me link to open
     * @throws IllegalArgumentException if the phone number is not usable
     */
    public static String whatsAppLink(InvoiceResponse invoice, String phone) {
        return WhatsApp.link(phone, billMessage(invoice));
    }

    /**
     * Voids an invoice that has no payment.
     *
     * @param invoiceId invoice to void (administrator only)
     * @param reason    why it is voided
     * @return the voided invoice
     * @throws ApiException 404 NOT_FOUND, 409 INVOICE_HAS_PAYMENTS / INVOICE_VOID, or the server cannot be reached
     */
    public InvoiceResponse voidInvoice(int invoiceId, String reason) {
        return rest.voidInvoice(invoiceId, reason);
    }
}
