package org.example.ishtirak.client.model;

import org.example.ishtirak.client.util.Format;
import org.example.ishtirak.client.util.Printing;
import org.example.ishtirak.common.payment.PaymentResponse;

import java.util.List;

/**
 * A payment that was just recorded, ready to show and to print.
 *
 * @param payment the server's answer: receipt number and what is still owed on the invoice
 * @param lines   the lines of the printable receipt
 */
public record PaymentReceipt(PaymentResponse payment, List<Printing.Line> lines) {

    /**
     * @return the confirmation shown at the counter, e.g. "Receipt RC202608-000012, remaining ..."
     */
    public String summary() {
        return "Receipt " + payment.receiptNo() + ", remaining on this invoice " + Format.lbp(payment.newBalance());
    }
}
