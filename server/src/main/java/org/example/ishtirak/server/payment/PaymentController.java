package org.example.ishtirak.server.payment;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.example.ishtirak.common.payment.PaymentHistoryItem;
import org.example.ishtirak.common.payment.PaymentRequest;
import org.example.ishtirak.common.payment.PaymentResponse;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST controller for the payments of an invoice; open to administrators and collectors.
 * A payment always belongs to an invoice, so the URLs are nested under /api/invoices/{id}.
 * Controller -> PaymentService -> PaymentRepository.
 */
@RestController
@Tag(name = "Payments", description = "Recording payments on an invoice and listing them")
@RequestMapping("/api/invoices/{id}/payments")
public class PaymentController {
    private final PaymentService paymentService;

    /**
     * Creates the controller with the service it delegates to.
     *
     * @param paymentService records and lists payments
     */
    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    /**
     * POST /api/invoices/{id}/payments - admin and collector.
     * 201 with the receipt number and the new balance of the invoice.
     * Errors: 400 VALIDATION_ERROR, 404 NOT_FOUND, 409 INVOICE_VOID, 409 OVERPAYMENT (amount above the balance).
     * A body that fails Bean Validation (amount missing or not a positive whole number, method not CASH
     * or TRANSFER) is answered with 400 VALIDATION_ERROR before this method runs.
     *
     * @param id      id of the invoice that is paid
     * @param request the amount in LBP and the payment method
     * @return the id and receipt number of the payment and the new balance of the invoice
     * @throws org.example.ishtirak.server.exception.ResourceNotFoundException 404 NOT_FOUND if the invoice
     *         does not exist
     * @throws org.example.ishtirak.server.exception.ConflictException 409 INVOICE_VOID if the invoice is
     *         void, 409 OVERPAYMENT if the amount is above the balance
     * @throws org.example.ishtirak.server.exception.UnauthorizedException 401 UNAUTHORIZED if the call is
     *         not authenticated
     */
    @Operation(summary = "Record a payment on an invoice",
            description = "POST /api/invoices/{id}/payments - admin and collector. 201 with the receipt number and "
                    + "the new balance of the invoice. Errors: 400 VALIDATION_ERROR, 404 NOT_FOUND, 409 "
                    + "INVOICE_VOID, 409 OVERPAYMENT (amount above the balance).")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentResponse recordPayment(@PathVariable Integer id,
                                         @Valid
                                         @RequestBody
                                         PaymentRequest request) {
        return paymentService.recordPayment(id, request);
    }

    /**
     * GET /api/invoices/{id}/payments - admin and collector.
     * 200 with the payment history of the invoice (Subscriber details screen). Errors: 404 NOT_FOUND.
     *
     * @param id id of the invoice
     * @return the payments of the invoice, oldest first, with the name of the user who received each one
     * @throws org.example.ishtirak.server.exception.ResourceNotFoundException 404 NOT_FOUND if the invoice
     *         does not exist
     */
    @Operation(summary = "List the payments of an invoice",
            description = "GET /api/invoices/{id}/payments - admin and collector. 200 with the payments of the "
                    + "invoice, oldest first. Errors: 404 NOT_FOUND.")
    @GetMapping
    public List<PaymentHistoryItem> getPayments(@PathVariable Integer id) {
        return paymentService.findPayments(id);
    }
}
