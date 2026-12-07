package org.example.ishtirak.server.subscription;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

/**
 * Spring Data repository for Subscription. "Active in a month" means the subscription overlaps
 * at least one day of that month.
 */
public interface SubscriptionRepository extends JpaRepository<Subscription, Integer> {
    /**
     * Checks whether a meter serial is registered, ignoring case.
     *
     * @param meterSerial the meter serial
     * @return true if a subscription has this meter serial
     */
    boolean existsByMeterSerialIgnoreCase(String meterSerial);

    /**
     * Checks whether a meter serial is registered on another subscription, ignoring case.
     *
     * @param meterSerial the meter serial
     * @param id          id of the subscription to leave out of the check
     * @return true if a subscription other than the given one has this meter serial
     */
    boolean existsByMeterSerialIgnoreCaseAndIdNot(String meterSerial, Integer id);

    /**
     * Lists the subscriptions of a subscriber, open and ended.
     *
     * @param subscriberId id of the subscriber
     * @return the subscriptions, oldest start date first
     */
    List<Subscription> findBySubscriberIdOrderByStartDateAsc(Integer subscriberId);

    /**
     * Subscriptions of a zone that overlap the month [monthStart, monthEnd].
     *
     * @param zoneId     id of the zone
     * @param monthStart first day of the month
     * @param monthEnd   last day of the month
     * @return the subscriptions with their subscriber loaded, sorted by subscriber name then meter serial
     */
    @Query("""
            select s from Subscription s
            join fetch s.subscriber sub
            where sub.zone.id = :zoneId
              and s.startDate <= :monthEnd
              and (s.endDate is null or s.endDate >= :monthStart)
            order by sub.fullName, s.meterSerial
            """)
    List<Subscription> findActiveInMonthByZone(@Param("zoneId") Integer zoneId,
                                               @Param("monthStart") LocalDate monthStart,
                                               @Param("monthEnd") LocalDate monthEnd);

    /**
     * All subscriptions that overlap the month, with subscriber and zone loaded for the billing run.
     *
     * @param monthStart first day of the month
     * @param monthEnd   last day of the month
     * @return the subscriptions, sorted by id
     */
    @Query("""
            select s from Subscription s
            join fetch s.subscriber sub
            join fetch sub.zone
            where s.startDate <= :monthEnd
              and (s.endDate is null or s.endDate >= :monthStart)
            order by s.id
            """)
    List<Subscription> findActiveInMonth(@Param("monthStart") LocalDate monthStart,
                                         @Param("monthEnd") LocalDate monthEnd);

    /**
     * True if the subscriber has a subscription not ended by today; this blocks closing the subscriber.
     *
     * @param subscriberId id of the subscriber
     * @param today        the current date
     * @return true if a subscription has no end date or an end date after today
     */
    @Query("""
            select count(s) > 0 from Subscription s
            where s.subscriber.id = :subscriberId
              and (s.endDate is null or s.endDate > :today)
            """)
    boolean existsActiveForSubscriber(@Param("subscriberId") Integer subscriberId,
                                      @Param("today") LocalDate today);
}
