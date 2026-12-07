package org.example.ishtirak.server.subscriber;

import org.example.ishtirak.common.subscriber.SubscriberRequest;
import org.example.ishtirak.common.subscriber.SubscriberResponse;
import org.example.ishtirak.server.zone.Zone;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Converts between the Subscriber entity and the subscriber DTOs of the common module, so controllers
 * never see entities. Used by SubscriberService. Text is trimmed and a blank address is stored as null.
 */
@Component
public class SubscriberMapper {
    /**
     * Builds a new, unsaved subscriber from a request. Its status is ACTIVE by default.
     *
     * @param request name, phone and address of the subscriber
     * @param zone    the zone the subscriber belongs to
     * @return the new entity, without an id
     */
    public Subscriber toEntity(SubscriberRequest request, Zone zone) {
        Subscriber subscriber = new Subscriber();
        updateEntity(subscriber, request, zone);
        return subscriber;
    }

    /**
     * Copies the trimmed name, phone and address of a request into a subscriber and sets its zone.
     * A null or blank address is stored as null.
     *
     * @param subscriber the entity to change
     * @param request    the new values
     * @param zone       the zone the subscriber belongs to
     */
    public void updateEntity(Subscriber subscriber, SubscriberRequest request, Zone zone) {
        subscriber.setFullName(request.fullName().trim());
        subscriber.setPhone(request.phone().trim());
        subscriber.setAddress(request.address() == null || request.address().isBlank() ? null : request.address().trim());
        subscriber.setZone(zone);
    }

    /**
     * Builds the DTO of a subscriber. Zone id and name are null if the subscriber has no zone.
     *
     * @param subscriber the entity to convert
     * @param balance    what the subscriber still owes, in LBP
     * @return the subscriber as sent to the client
     */
    public SubscriberResponse toResponse(Subscriber subscriber, BigDecimal balance) {
        Zone zone = subscriber.getZone();
        return new SubscriberResponse(
                subscriber.getId(),
                subscriber.getFullName(),
                subscriber.getPhone(),
                subscriber.getAddress(),
                zone != null ? zone.getId() : null,
                zone != null ? zone.getName() : null,
                subscriber.getStatus(),
                subscriber.getCreatedAt(),
                balance
        );
    }
}
