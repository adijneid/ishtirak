package org.example.ishtirak.client.service;

import org.example.ishtirak.client.api.ApiClient;
import org.example.ishtirak.client.api.ApiException;
import org.example.ishtirak.common.dto.PageResponse;
import org.example.ishtirak.common.subscriber.SubscriberDetailResponse;
import org.example.ishtirak.common.subscriber.SubscriberRequest;
import org.example.ishtirak.common.subscriber.SubscriberResponse;
import org.example.ishtirak.common.subscriber.SubscriberStatus;

import java.util.List;
import java.util.Locale;

/** Subscribers: searching the list, the details of one subscriber, and the administrator's changes. */
public class SubscriberService {
    /** Rows of one page of the subscribers screen. */
    public static final int PAGE_SIZE = 25;
    /** Choices of the status filter; the first one means "no filter". */
    public static final List<String> STATUS_FILTERS = List.of("All statuses", "Active", "Closed");
    /** Largest list the payment counter shows for one search. */
    private static final int COUNTER_RESULTS = 30;

    private final ApiClient rest;

    /**
     * Creates the service. Called once, by {@link Services}.
     *
     * @param rest REST client used for the calls
     */
    public SubscriberService(ApiClient rest) {
        this.rest = rest;
    }

    /**
     * Loads one page of the subscriber list.
     *
     * @param zoneId       zone to show, or null for all zones
     * @param statusFilter one of {@link #STATUS_FILTERS}
     * @param search       part of a name or phone number, or empty
     * @param page         page number, starting at 0
     * @return the page with its position in the whole result
     * @throws ApiException if the server refuses the call or cannot be reached
     */
    public PageResponse<SubscriberResponse> search(Integer zoneId, String statusFilter, String search, int page) {
        // the filter shows "Active"/"Closed"; the API expects ACTIVE/CLOSED and nothing for "all"
        String status = statusFilter == null || statusFilter.equals(STATUS_FILTERS.get(0))
                ? null : statusFilter.toUpperCase(Locale.ROOT);
        return rest.getSubscribers(zoneId, status, search, page, PAGE_SIZE);
    }

    /**
     * Searches the active subscribers for the payment counter.
     *
     * @param search part of a name or phone number
     * @return the first matches, with their balances
     * @throws ApiException if the server refuses the call or cannot be reached
     */
    public List<SubscriberResponse> searchActive(String search) {
        return rest.getSubscribers(null, SubscriberStatus.ACTIVE.name(), search, 0, COUNTER_RESULTS).content();
    }

    /**
     * Loads the details of one subscriber.
     *
     * @param id subscriber to show
     * @return the subscriber with the balance and all subscriptions
     * @throws ApiException 404 NOT_FOUND, or the server cannot be reached
     */
    public SubscriberDetailResponse get(int id) {
        return rest.getSubscriber(id);
    }

    /**
     * Creates a subscriber or changes an existing one.
     *
     * @param id      subscriber to change, or null to create a new one
     * @param request the values of the form
     * @return the saved subscriber
     * @throws ApiException 400 VALIDATION_ERROR, 404 NOT_FOUND, 409 DUPLICATE_PHONE, or the server cannot be reached
     */
    public SubscriberResponse save(Integer id, SubscriberRequest request) {
        return id == null ? rest.createSubscriber(request) : rest.updateSubscriber(id, request);
    }

    /**
     * Closes a subscriber who has no active meter and no unpaid balance (administrator only).
     *
     * @param id subscriber to close
     * @return the closed subscriber
     * @throws ApiException 404 NOT_FOUND, 409 HAS_OPEN_ITEMS, or the server cannot be reached
     */
    public SubscriberResponse close(int id) {
        return rest.closeSubscriber(id);
    }

    /**
     * Gives the display name of a status. Makes no call to the server.
     *
     * @param status status of a subscriber
     * @return the status as shown to the user: "Active" or "Closed"
     */
    public static String statusName(SubscriberStatus status) {
        return status == SubscriberStatus.ACTIVE ? "Active" : "Closed";
    }
}
