package org.example.ishtirak.server.billing;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.example.ishtirak.common.billing.BillingRunRequest;
import org.example.ishtirak.common.billing.BillingRunResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller for the monthly billing run. The whole class is marked @PreAuthorize.
 * Controller -> BillingService (uses BillingCalculator) -> tariff, reading and invoice repositories.
 * Errors of the run: 400 VALIDATION_ERROR (month missing), 404 TARIFF_NOT_FOUND (no tariff for the month).
 */
@RestController
@Tag(name = "Billing", description = "The monthly billing run (administrator)")
@RequestMapping("/api/billing")
@PreAuthorize("hasRole('ADMIN')")
public class BillingController {
    private final BillingService billingService;

    /**
     * Creates the controller with the service it delegates to.
     *
     * @param billingService runs the monthly billing
     */
    public BillingController(BillingService billingService) {
        this.billingService = billingService;
    }

    /**
     * 200 (not 201): a repeated run is allowed and may create nothing.
     * A body without a month is answered with 400 VALIDATION_ERROR before this method runs, and a caller
     * who is not an administrator with 403 FORBIDDEN.
     *
     * @param request the month to bill (yyyy-MM)
     * @return the number of invoices created and skipped, the subscriptions without a reading and the
     *         total billed
     * @throws org.example.ishtirak.server.exception.ResourceNotFoundException 404 TARIFF_NOT_FOUND if no
     *         tariff has been entered for the month
     * @throws org.example.ishtirak.server.exception.ConflictException 409 BILLING_IN_PROGRESS if the same
     *         month is being billed by another call right now
     */
    @Operation(summary = "Generate the invoices of a month",
            description = "200 (not 201): a repeated run is allowed and may create nothing.")
    @PostMapping("/runs")
    public BillingRunResponse run(
            @Valid
            @RequestBody
            BillingRunRequest request) {
        return billingService.generateInvoices(request.month());
    }
}
