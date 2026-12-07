package org.example.ishtirak.common.subscriber;


import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * One subscriber, returned by the /api/subscribers endpoints (response).
 *
 * @param id        id of the subscriber
 * @param fullName  name of the subscriber
 * @param phone     phone number, unique among subscribers
 * @param address   optional, may be null
 * @param zoneId    id of the subscriber's zone
 * @param zoneName  name of the subscriber's zone
 * @param status    ACTIVE or CLOSED
 * @param createdAt when the subscriber was registered
 * @param balance   what the subscriber still owes over all non-voided invoices, in LBP
 */
public record SubscriberResponse(
        Integer id,
        String fullName,
        String phone,
        String address,
        Integer zoneId,
        String zoneName,
        SubscriberStatus status,
        LocalDateTime createdAt,
        BigDecimal balance
) {
}
