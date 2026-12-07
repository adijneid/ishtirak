package org.example.ishtirak.common.subscriber;

/** Lifecycle of a subscriber. */
public enum SubscriberStatus {
    /** Can have subscriptions and be billed. */
    ACTIVE,
    /** Closed with nothing owed and no active subscription; kept for history, never deleted. */
    CLOSED
}
