package org.example.ishtirak.server.controller;

import jakarta.validation.Valid;
import org.example.ishtirak.common.dto.InvoiceResponse;
import org.example.ishtirak.common.dto.PaymentHistoryItem;
import org.example.ishtirak.common.dto.PaymentRequest;
import org.example.ishtirak.common.dto.PaymentResponse;
import org.example.ishtirak.common.dto.VoidInvoiceRequest;
import org.example.ishtirak.server.security.AdminOnly;
import org.example.ishtirak.server.service.InvoiceService;
import org.example.ishtirak.server.service.PaymentService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.YearMonth;
import java.util.List;

/**
 * REST controller for invoices and their payments. Listing and recording payments are open to
 * collectors too; voiding is marked @AdminOnly.
 * Controller -> InvoiceService / PaymentService -> invoice and payment repositories.
 */
@RestController
@RequestMapping("/api/invoices")
public class InvoiceController {
    private final InvoiceService invoiceService;
    private final PaymentService paymentService;

    public InvoiceController(InvoiceService invoiceService, PaymentService paymentService) {
        this.invoiceService = invoiceService;
        this.paymentService = paymentService;
    }

    /**
     * GET /api/invoices - admin and collector.
     * Optional query parameters: month (yyyy-MM), subscriberId, status (UNPAID, PARTIAL, PAID or VOID).
     * 200 with the matching invoices; paid, balance and status are computed from the payments.
     * Errors: 400 VALIDATION_ERROR (bad month or status), 404 NOT_FOUND (unknown subscriber).
     */
    @GetMapping
    public List<InvoiceResponse> getAll(@RequestParam(required = false) YearMonth month,
                                        @RequestParam(required = false) Integer subscriberId,
                                        @RequestParam(required = false) String status) {
        return invoiceService.findAll(month, subscriberId, status);
    }

    /**
     * POST /api/invoices/{id}/void - admin only.
     * 200 with the invoice, now VOID.
     * Errors: 400 VALIDATION_ERROR (reason missing), 404 NOT_FOUND, 409 INVOICE_VOID (already void),
     * 409 INVOICE_HAS_PAYMENTS.
     */
    @AdminOnly
    @PostMapping("/{id}/void")
    public InvoiceResponse voidInvoice(@PathVariable Integer id,
                                       @Valid
                                       @RequestBody
                                       VoidInvoiceRequest request) {
        return invoiceService.voidInvoice(id, request);
    }

    /**
     * POST /api/invoices/{id}/payments - admin and collector.
     * 201 with the receipt number and the new balance of the invoice.
     * Errors: 400 VALIDATION_ERROR, 404 NOT_FOUND, 409 INVOICE_VOID, 409 OVERPAYMENT (amount above the balance).
     */
    @PostMapping("/{id}/payments")
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentResponse recordPayment(@PathVariable Integer id,
                                         @Valid
                                         @RequestBody
                                         PaymentRequest request) {
        return paymentService.recordPayment(id, request);
    }

    /** Payments history of one invoice (V4 Subscriber Details). */
    @GetMapping("/{id}/payments")
    public List<PaymentHistoryItem> getPayments(@PathVariable Integer id) {
        return invoiceService.findPayments(id);
    }
}
