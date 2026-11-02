package org.example.ishtirak.common.model;

/** How a payment was made; stored in payment.method and sent in PaymentRequest.method. */
public enum PaymentMethod {
    /** Cash handed to the admin or a collector. */
    CASH,
    /** Bank or money transfer. */
    TRANSFER
}
