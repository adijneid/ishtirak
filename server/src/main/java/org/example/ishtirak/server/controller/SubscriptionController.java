package org.example.ishtirak.server.controller;

import jakarta.validation.Valid;
import org.example.ishtirak.common.dto.SubscriptionEndRequest;
import org.example.ishtirak.common.dto.SubscriptionRequest;
import org.example.ishtirak.common.dto.SubscriptionResponse;
import org.example.ishtirak.server.security.AdminOnly;
import org.example.ishtirak.server.service.SubscriptionService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller for subscriptions (one meter of a subscriber, with its amperage).
 * The whole class is marked @AdminOnly, so a COLLECTOR gets 403 FORBIDDEN.
 * Controller -> SubscriptionService -> SubscriptionRepository; the DTOs come from the common module.
 */
@RestController
@RequestMapping("/api/subscriptions")
@AdminOnly
public class SubscriptionController {
    private final SubscriptionService subscriptionService;

    public SubscriptionController(SubscriptionService subscriptionService) {
        this.subscriptionService = subscriptionService;
    }

    /**
     * GET /api/subscriptions/{id} - admin only.
     * 200 with the subscription. Errors: 404 NOT_FOUND.
     */
    @GetMapping("/{id}")
    public SubscriptionResponse getById(@PathVariable Integer id) {
        return subscriptionService.findById(id);
    }

    /**
     * POST /api/subscriptions - admin only.
     * 201 with the new subscription.
     * Errors: 400 VALIDATION_ERROR (e.g. amperage not a multiple of 5), 404 NOT_FOUND (subscriber),
     * 409 SUBSCRIBER_CLOSED, 409 DUPLICATE_METER.
     */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SubscriptionResponse create(
            @Valid
            @RequestBody
            SubscriptionRequest request) {
        return subscriptionService.create(request);
    }

    /**
     * PUT /api/subscriptions/{id} - admin only.
     * 200 with the updated subscription.
     * Errors: 400 VALIDATION_ERROR (amperage, or a different subscriberId), 404 NOT_FOUND,
     * 409 SUBSCRIBER_CLOSED, DUPLICATE_METER, SUBSCRIPTION_HAS_READINGS or INVALID_END_DATE.
     */
    @PutMapping("/{id}")
    public SubscriptionResponse update(@PathVariable Integer id,
                                       @Valid
                                       @RequestBody
                                       SubscriptionRequest request) {
        return subscriptionService.update(id, request);
    }

    /**
     * PATCH /api/subscriptions/{id}/end - admin only.
     * 200 with the subscription and its end date.
     * Errors: 400 VALIDATION_ERROR, 404 NOT_FOUND, 409 INVALID_END_DATE (before the start date or the last reading).
     */
    @PatchMapping("/{id}/end")
    public SubscriptionResponse end(@PathVariable Integer id,
                                    @Valid
                                    @RequestBody
                                    SubscriptionEndRequest request) {
        return subscriptionService.end(id, request);
    }
}
