package org.example.ishtirak.client.service;

import org.example.ishtirak.client.api.ApiClient;
import org.example.ishtirak.client.api.ApiException;
import org.example.ishtirak.common.subscription.SubscriptionRequest;
import org.example.ishtirak.common.subscription.SubscriptionResponse;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Subscriptions (the meters of a subscriber), administrator only. */
public class SubscriptionService {
    private final ApiClient rest;

    /**
     * Creates the service. Called once, by {@link Services}.
     *
     * @param rest REST client used for the calls
     */
    public SubscriptionService(ApiClient rest) {
        this.rest = rest;
    }

    /**
     * Lists the choices of the amperage box of the subscription form. Makes no call to the server.
     *
     * @return the amperages a subscription can have: 5 A to 60 A in steps of 5
     */
    public static List<Integer> amperages() {
        List<Integer> values = new ArrayList<>();
        for (int amperage = 5; amperage <= 60; amperage += 5) {
            values.add(amperage);
        }
        return values;
    }

    /**
     * Adds a meter to a subscriber.
     *
     * @param request the values of the new meter
     * @return the created subscription
     * @throws ApiException 400 VALIDATION_ERROR, 409 DUPLICATE_METER / SUBSCRIBER_CLOSED, or the server cannot be reached
     */
    public SubscriptionResponse create(SubscriptionRequest request) {
        return rest.createSubscription(request);
    }

    /**
     * Changes an existing subscription.
     *
     * @param id      subscription to change
     * @param request the new values
     * @return the changed subscription
     * @throws ApiException 400 VALIDATION_ERROR, 404 NOT_FOUND, 409 DUPLICATE_METER / SUBSCRIPTION_HAS_READINGS,
     *                      or the server cannot be reached
     */
    public SubscriptionResponse update(int id, SubscriptionRequest request) {
        return rest.updateSubscription(id, request);
    }

    /**
     * Ends a subscription on a given day.
     *
     * @param id      subscription to end
     * @param endDate its last day
     * @return the ended subscription
     * @throws ApiException 404 NOT_FOUND, 409 INVALID_END_DATE, or the server cannot be reached
     */
    public SubscriptionResponse end(int id, LocalDate endDate) {
        return rest.endSubscription(id, endDate);
    }
}
