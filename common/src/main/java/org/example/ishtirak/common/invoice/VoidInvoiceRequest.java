package org.example.ishtirak.common.invoice;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Body of POST /api/invoices/{id}/void (request).
 *
 * @param reason why the invoice is voided (required, at most 200 characters); kept on the invoice
 */
public record VoidInvoiceRequest(
        @NotBlank
        @Size(max = 200)
        String reason
) {
}
