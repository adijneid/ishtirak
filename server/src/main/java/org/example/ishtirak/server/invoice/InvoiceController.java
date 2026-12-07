package org.example.ishtirak.server.invoice;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.example.ishtirak.common.invoice.InvoiceResponse;
import org.example.ishtirak.common.invoice.VoidInvoiceRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.YearMonth;
import java.util.List;

/**
 * REST controller for invoices. Listing is open to collectors too; voiding is marked @PreAuthorize.
 * The payments of an invoice have their own controller (PaymentController).
 * Controller -> InvoiceService -> InvoiceRepository.
 */
@RestController
@Tag(name = "Invoices", description = "Listing invoices and voiding them")
@RequestMapping("/api/invoices")
public class InvoiceController {
    private final InvoiceService invoiceService;

    /**
     * Creates the controller with the service it delegates to.
     *
     * @param invoiceService lists and voids invoices
     */
    public InvoiceController(InvoiceService invoiceService) {
        this.invoiceService = invoiceService;
    }

    /**
     * GET /api/invoices - admin and collector.
     * Optional query parameters: month (yyyy-MM), subscriberId, status (UNPAID, PARTIAL, PAID or VOID).
     * 200 with the matching invoices; paid, balance and status are computed from the payments.
     * Errors: 400 VALIDATION_ERROR (bad month or status), 404 NOT_FOUND (unknown subscriber).
     * A month that is not yyyy-MM or a subscriberId that is not a number is answered with
     * 400 VALIDATION_ERROR before this method runs.
     *
     * @param month        only the invoices of this month; null for every month
     * @param subscriberId only the invoices of this subscriber; null for every subscriber
     * @param status       only the invoices with this status (UNPAID, PARTIAL, PAID or VOID, any letter
     *                     case); null or blank for every status
     * @return the matching invoices with their paid amount, balance and status
     * @throws org.example.ishtirak.server.exception.BadRequestException 400 VALIDATION_ERROR if the status
     *         is not UNPAID, PARTIAL, PAID or VOID
     * @throws org.example.ishtirak.server.exception.ResourceNotFoundException 404 NOT_FOUND if the
     *         subscriber does not exist
     */
    @Operation(summary = "List invoices",
            description = "GET /api/invoices - admin and collector. Optional query parameters: month (yyyy-MM), "
                    + "subscriberId, status (UNPAID, PARTIAL, PAID or VOID). 200 with the matching invoices; "
                    + "paid, balance and status are computed from the payments. Errors: 400 VALIDATION_ERROR "
                    + "(bad month or status), 404 NOT_FOUND (unknown subscriber).")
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
     * A body without a reason is answered with 400 VALIDATION_ERROR before this method runs, and a caller
     * who is not an administrator with 403 FORBIDDEN.
     *
     * @param id      id of the invoice to void
     * @param request the reason of the voiding
     * @return the invoice, now VOID
     * @throws org.example.ishtirak.server.exception.ResourceNotFoundException 404 NOT_FOUND if the invoice
     *         does not exist
     * @throws org.example.ishtirak.server.exception.ConflictException 409 INVOICE_VOID if the invoice is
     *         already void, 409 INVOICE_HAS_PAYMENTS if a payment was recorded on it
     */
    @Operation(summary = "Void an invoice",
            description = "POST /api/invoices/{id}/void - admin only. 200 with the invoice, now VOID. Errors: 400 "
                    + "VALIDATION_ERROR (reason missing), 404 NOT_FOUND, 409 INVOICE_VOID (already void), 409 "
                    + "INVOICE_HAS_PAYMENTS.")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/{id}/void")
    public InvoiceResponse voidInvoice(@PathVariable Integer id,
                                       @Valid
                                       @RequestBody
                                       VoidInvoiceRequest request) {
        return invoiceService.voidInvoice(id, request);
    }
}
