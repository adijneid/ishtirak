package org.example.ishtirak.common.dto;

import org.example.ishtirak.common.model.SubscriberStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * One subscriber, returned by the /api/subscribers endpoints (response).
 *
 * @param address   optional, may be null
 * @param zoneName  name of the subscriber's zone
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
