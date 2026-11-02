package org.example.ishtirak.common.dto;

import java.util.List;

/**
 * Result of GET /api/subscribers/{id} (response): the subscriber with its balance and all its
 * subscriptions, oldest first.
 */
public record SubscriberDetailResponse(
        SubscriberResponse subscriber,
        List<SubscriptionResponse> subscriptions
) {
}
