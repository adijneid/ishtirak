package org.example.ishtirak.common.subscriber;

import org.example.ishtirak.common.subscription.SubscriptionResponse;

import java.util.List;

/**
 * Result of GET /api/subscribers/{id} (response): the subscriber with its balance and all its
 * subscriptions, oldest first.
 *
 * @param subscriber    the subscriber, with the balance still owed in LBP
 * @param subscriptions all subscriptions (meters) of the subscriber, ended ones included, oldest first
 */
public record SubscriberDetailResponse(
        SubscriberResponse subscriber,
        List<SubscriptionResponse> subscriptions
) {
}
