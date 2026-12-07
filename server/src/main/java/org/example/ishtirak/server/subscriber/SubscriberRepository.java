package org.example.ishtirak.server.subscriber;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

/**
 * Spring Data repository for Subscriber; queries are derived from the method names.
 * JpaSpecificationExecutor lets SubscriberService build the optional zone/status/search filter.
 */
public interface SubscriberRepository extends JpaRepository<Subscriber, Integer>, JpaSpecificationExecutor<Subscriber> {
    /**
     * Checks whether a phone number is used by a subscriber.
     *
     * @param phone the phone number
     * @return true if a subscriber has this phone
     */
    boolean existsByPhone(String phone);

    /**
     * Checks whether a phone number is used by another subscriber.
     *
     * @param phone the phone number
     * @param id    id of the subscriber to leave out of the check
     * @return true if a subscriber other than the given one has this phone
     */
    boolean existsByPhoneAndIdNot(String phone, Integer id);

    /**
     * Checks whether a zone has subscribers; this blocks deleting the zone.
     *
     * @param zoneId id of the zone
     * @return true if at least one subscriber belongs to the zone
     */
    boolean existsByZoneId(Integer zoneId);

    /**
     * Counts the subscribers of a zone, active and closed.
     *
     * @param zoneId id of the zone
     * @return the number of subscribers in the zone
     */
    long countByZoneId(Integer zoneId);
}
