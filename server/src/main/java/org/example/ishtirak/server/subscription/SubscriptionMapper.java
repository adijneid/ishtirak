package org.example.ishtirak.server.subscription;

import org.example.ishtirak.common.subscription.SubscriptionRequest;
import org.example.ishtirak.common.subscription.SubscriptionResponse;
import org.example.ishtirak.server.subscriber.Subscriber;
import org.springframework.stereotype.Component;

/**
 * Converts between the Subscription entity and the subscription DTOs of the common module.
 * Used by SubscriptionService and SubscriberService; the active flag is computed from the end date.
 */
@Component
public class SubscriptionMapper {
    /**
     * Builds a new, unsaved and open subscription from a request. The meter serial is trimmed.
     *
     * @param request    meter serial, amperage, initial reading and start date
     * @param subscriber the subscriber who owns the meter
     * @return the new entity, without an id or end date
     */
    public Subscription toEntity(SubscriptionRequest request, Subscriber subscriber) {
        Subscription subscription = new Subscription();
        subscription.setSubscriber(subscriber);
        subscription.setMeterSerial(request.meterSerial().trim());
        subscription.setAmperage(request.amperage().shortValue());
        subscription.setInitialReading(request.initialReading());
        subscription.setStartDate(request.startDate());
        return subscription;
    }

    /**
     * Builds the DTO of a subscription.
     *
     * @param subscription the entity to convert
     * @return the subscription as sent to the client, with its active flag for today
     */
    public SubscriptionResponse toResponse(Subscription subscription) {
        return new SubscriptionResponse(
                subscription.getId(),
                subscription.getSubscriber().getId(),
                subscription.getMeterSerial(),
                subscription.getAmperage(),
                subscription.getInitialReading(),
                subscription.getStartDate(),
                subscription.getEndDate(),
                subscription.isActiveNow()
        );
    }
}
