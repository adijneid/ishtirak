package org.example.ishtirak.client.service;

import org.example.ishtirak.client.api.ApiClient;
import org.example.ishtirak.client.api.ApiException;
import org.example.ishtirak.client.model.PaymentReceipt;
import org.example.ishtirak.client.session.SessionContext;
import org.example.ishtirak.client.util.Printing;
import org.example.ishtirak.common.invoice.InvoiceResponse;
import org.example.ishtirak.common.payment.PaymentMethod;
import org.example.ishtirak.common.payment.PaymentRequest;
import org.example.ishtirak.common.payment.PaymentResponse;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

/** Recording payments at the counter. */
public class PaymentService {
    private final ApiClient rest;

    /**
     * Creates the service. Called once, by {@link Services}.
     *
     * @param rest REST client used for the calls
     */
    public PaymentService(ApiClient rest) {
        this.rest = rest;
    }

    /**
     * Lists the choices of the method box of the payment counter. Makes no call to the server.
     *
     * @return the payment methods the counter offers: CASH, TRANSFER
     */
    public static List<String> methods() {
        return Arrays.stream(PaymentMethod.values()).map(Enum::name).toList();
    }

    /**
     * Records a full or partial payment on an invoice and prepares its receipt.
     *
     * @param invoice the invoice being paid
     * @param amount  amount received, in LBP
     * @param method  CASH or TRANSFER
     * @return the receipt of the payment, received by the logged-in user
     * @throws ApiException 400 VALIDATION_ERROR, 409 OVERPAYMENT / INVOICE_VOID, or the server cannot be reached
     */
    public PaymentReceipt pay(InvoiceResponse invoice, BigDecimal amount, String method) {
        PaymentResponse payment = rest.recordPayment(invoice.id(), new PaymentRequest(amount, method));
        return new PaymentReceipt(payment, Printing.receiptLines(payment, invoice, amount, method,
                SessionContext.getFullName(), LocalDateTime.now()));
    }
}
