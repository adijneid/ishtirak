package org.example.ishtirak.common.payment;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

/**
 * Body of POST /api/invoices/{id}/payments (request). Partial payments are allowed, overpayment is not.
 *
 * @param amount whole LBP, more than 0 and at most the invoice balance
 * @param method "CASH" or "TRANSFER" (see PaymentMethod)
 */
public record PaymentRequest(
        @NotNull
        @Positive
        @Digits(integer = 14, fraction = 0)
        BigDecimal amount,
        @NotBlank
        @Pattern(regexp = "CASH|TRANSFER", message = "must be CASH or TRANSFER")
        String method
) {
}
