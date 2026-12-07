package org.example.ishtirak.server.invoice;

import org.example.ishtirak.server.reading.MeterReading;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * JPA entity for the invoice table: the bill of one meter reading, amounts in LBP.
 * The paid amount and the status are not stored; they are computed from the payment table.
 */
@Entity
@Table(name = "invoice")
@Getter
@Setter
public class Invoice {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "invoice_id")
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reading_id", nullable = false, updatable = false)
    private MeterReading reading;

    /** Snapshot, see proposal normalization rationale. */
    @Column(name = "consumption_kwh", nullable = false, updatable = false, precision = 10, scale = 1)
    private BigDecimal consumptionKwh;

    /** Snapshot, see proposal normalization rationale. */
    @Column(name = "amount_due", nullable = false, updatable = false, precision = 14, scale = 0)
    private BigDecimal amountDue;

    @Column(name = "issued_at", nullable = false, updatable = false)
    private LocalDateTime issuedAt = LocalDateTime.now();

    /** A voided invoice is kept but ignored in balances and reports; voidReason says why. */
    @Column(nullable = false)
    private boolean voided = false;

    @Column(name = "void_reason", length = 200)
    private String voidReason;

    /** Optimistic-lock counter: an update based on a stale copy of the row fails instead of overwriting. */
    @Version
    @Column(nullable = false)
    private long version;
}
