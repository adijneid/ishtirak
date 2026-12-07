package org.example.ishtirak.server.subscription;

import org.example.ishtirak.server.subscriber.Subscriber;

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

    /** Optimistic-lock counter: an update based on a stale copy of the row fails instead of overwriting. */
    @Version
    @Column(nullable = false)
    private long version;

    /**
     * A subscription is active in a month if it overlaps any day of that month.
     *
     * @param month the month to check
     * @return true if the subscription started by the end of the month and had not ended before its first day
     */
    public boolean isActiveIn(YearMonth month) {
        return !startDate.isAfter(month.atEndOfMonth())
                && (endDate == null || !endDate.isBefore(month.atDay(1)));
    }

    /**
     * Active today: not ended, or ending in the future.
     *
     * @return true if the end date is null or after today
     */
    public boolean isActiveNow() {
        return endDate == null || endDate.isAfter(LocalDate.now());
    }
}
