package org.example.ishtirak.server.payment;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.example.ishtirak.server.invoice.Invoice;
import org.example.ishtirak.server.user.AppUser;
import org.example.ishtirak.common.payment.PaymentMethod;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * JPA entity for the payment table: one full or partial payment on an invoice.
 * Every column is updatable = false: a payment is never edited after it is recorded.
 */
@Entity
@Table(name = "payment")
@Getter
@Setter
public class Payment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "payment_id")
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invoice_id", nullable = false, updatable = false)
    private Invoice invoice;

    /** Unique receipt number RCyyyyMM-nnnnnn, numbered by the receipt_no_seq sequence. */
    @Column(name = "receipt_no", nullable = false, unique = true, updatable = false, length = 20)
    private String receiptNo;

    /** Amount paid in whole Lebanese pounds (LBP). */
    @Column(nullable = false, updatable = false, precision = 14, scale = 0)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 10)
    private PaymentMethod method;

    @Column(name = "paid_at", nullable = false, updatable = false)
    private LocalDateTime paidAt = LocalDateTime.now();

    /** The user (admin or collector) who received the money. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "received_by", nullable = false, updatable = false)
    private AppUser receivedBy;
}
