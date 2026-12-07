package org.example.ishtirak.server.reading;

import org.example.ishtirak.server.subscription.Subscription;
import org.example.ishtirak.server.user.AppUser;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * JPA entity for the meter_reading table: the meter value (kWh) of one subscription for one month.
 * There is at most one reading per subscription and month.
 */
@Entity
@Table(name = "meter_reading",
        uniqueConstraints = {
                @UniqueConstraint(
                        columnNames = {"subscription_id", "billing_month"}
                )})
@Getter
@Setter
public class MeterReading {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "reading_id")
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subscription_id", nullable = false)
    private Subscription subscription;

    /** Always the first day of the month. */
    @Column(name = "billing_month", nullable = false)
    private LocalDate billingMonth;

    @Column(name = "reading_value", nullable = false, precision = 10, scale = 1)
    private BigDecimal readingValue;

    @Column(name = "read_at", nullable = false)
    private LocalDateTime readAt = LocalDateTime.now();

    /** The user who entered the reading. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "read_by", nullable = false)
    private AppUser readBy;

    /** Optimistic-lock counter: an update based on a stale copy of the row fails instead of overwriting. */
    @Version
    @Column(nullable = false)
    private long version;
}
