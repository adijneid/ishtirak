package org.example.ishtirak.common.invoice;

/** Computed from payments, never stored (see proposal, normalization rationale). */
public enum InvoiceStatus {
    /** Nothing paid yet. */
    UNPAID,
    /** Partly paid, a balance remains. */
    PARTIAL,
    /** Fully paid. */
    PAID,
    /** Cancelled by the admin; ignored in balances and reports. */
    VOID
}
