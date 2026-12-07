package org.example.ishtirak.server.reading;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Spring Data repository for MeterReading; all queries are derived from the method names. */
public interface MeterReadingRepository extends JpaRepository<MeterReading, Integer> {
    /**
     * The reading of a subscription for one month.
     *
     * @param subscriptionId id of the subscription
     * @param billingMonth   first day of the month
     * @return the reading, or empty if none was entered for the month
     */
    Optional<MeterReading> findBySubscriptionIdAndBillingMonth(Integer subscriptionId, LocalDate billingMonth);

    /**
     * The previous reading: the latest one strictly before the month.
     *
     * @param subscriptionId id of the subscription
     * @param billingMonth   first day of the month
     * @return the latest earlier reading, or empty if the subscription has none before the month
     */
    Optional<MeterReading> findTopBySubscriptionIdAndBillingMonthLessThanOrderByBillingMonthDesc(
            Integer subscriptionId, LocalDate billingMonth);

    /**
     * The next reading: the earliest one strictly after the month.
     *
     * @param subscriptionId id of the subscription
     * @param billingMonth   first day of the month
     * @return the earliest later reading, or empty if the subscription has none after the month
     */
    Optional<MeterReading> findTopBySubscriptionIdAndBillingMonthGreaterThanOrderByBillingMonthAsc(
            Integer subscriptionId, LocalDate billingMonth);

    /**
     * Every reading of a subscription strictly before the month, oldest first.
     *
     * @param subscriptionId id of the subscription
     * @param billingMonth   first day of the month
     * @return the earlier readings; empty if there is none
     */
    List<MeterReading> findBySubscriptionIdAndBillingMonthLessThanOrderByBillingMonthAsc(
            Integer subscriptionId, LocalDate billingMonth);

    /**
     * The most recent reading of a subscription.
     *
     * @param subscriptionId id of the subscription
     * @return the reading of the latest month, or empty if the subscription has no reading
     */
    Optional<MeterReading> findTopBySubscriptionIdOrderByBillingMonthDesc(Integer subscriptionId);

    /**
     * Tells whether a subscription has at least one reading.
     *
     * @param subscriptionId id of the subscription
     * @return true if a reading exists for the subscription
     */
    boolean existsBySubscriptionId(Integer subscriptionId);
}
