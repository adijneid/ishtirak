package org.example.ishtirak.common.subscription;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * One subscription, returned by /api/subscriptions and inside SubscriberDetailResponse (response).
 *
 * @param id             id of the subscription
 * @param subscriberId   id of the subscriber who owns it
 * @param meterSerial    serial number of the meter
 * @param amperage       subscribed amperage, in A
 * @param initialReading meter value at the start, in kWh
 * @param startDate      first day of the subscription
 * @param endDate       last day of the subscription; null while it is open
 * @param active         true if the subscription has not ended as of today (computed)
 */
public record SubscriptionResponse(
        Integer id,
        Integer subscriberId,
        String meterSerial,
        int amperage,
        BigDecimal initialReading,
        LocalDate startDate,
        LocalDate endDate,
        boolean active
) {
}
