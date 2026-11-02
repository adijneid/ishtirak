package org.example.ishtirak.server.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;

/**
 * JPA entity for the subscription table: one meter of a subscriber, with its amperage,
 * initial reading and start/end dates.
 */
@Entity
@Table(name = "subscription")
@Getter
@Setter
public class Subscription {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "subscription_id")
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subscriber_id", nullable = false)
    private Subscriber subscriber;

    @Column(name = "meter_serial", nullable = false, unique = true, length = 30)
    private String meterSerial;

    /** Subscribed amperage in A: 5 to 60, multiple of 5. */
    @Column(nullable = false)
    private Short amperage;

    /** Meter value (kWh) when the subscription starts; the previous reading of its first month. */
    @Column(name = "initial_reading", nullable = false, precision = 10, scale = 1)
    private BigDecimal initialReading;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    /** Last day of the subscription; null while it is open. */
    @Column(name = "end_date")
    private LocalDate endDate;

    /** A subscription is active in a month if it overlaps any day of that month. */
    public boolean isActiveIn(YearMonth month) {
        return !startDate.isAfter(month.atEndOfMonth())
                && (endDate == null || !endDate.isBefore(month.atDay(1)));
    }

    /** Active today: not ended, or ending in the future. */
    public boolean isActiveNow() {
        return endDate == null || endDate.isAfter(LocalDate.now());
    }
}
