package org.example.ishtirak.server.subscription;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.example.ishtirak.common.subscription.SubscriptionEndRequest;
import org.example.ishtirak.common.subscription.SubscriptionRequest;
import org.example.ishtirak.common.subscription.SubscriptionResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller for subscriptions (one meter of a subscriber, with its amperage).
 * The whole class is marked @PreAuthorize, so a COLLECTOR gets 403 FORBIDDEN.
 * Controller -> SubscriptionService -> SubscriptionRepository; the DTOs come from the common module.
 */
@RestController
@Tag(name = "Subscriptions", description = "The meters of a subscriber (administrator)")
@RequestMapping("/api/subscriptions")
@PreAuthorize("hasRole('ADMIN')")
public class SubscriptionController {
    private final SubscriptionService subscriptionService;

    /**
     * Creates the controller.
     *
     * @param subscriptionService business rules for subscriptions
     */
    public SubscriptionController(SubscriptionService subscriptionService) {
        this.subscriptionService = subscriptionService;
    }

    /**
     * GET /api/subscriptions/{id} - admin only.
     * 200 with the subscription. Errors: 404 NOT_FOUND.
     *
     * @param id id of the subscription
     * @return the subscription
     * @throws org.example.ishtirak.server.exception.ResourceNotFoundException 404 NOT_FOUND if no
     *         subscription has this id
     */
    @Operation(summary = "Get a subscription",
            description = "GET /api/subscriptions/{id} - admin only. 200 with the subscription. Errors: 404 "
                    + "NOT_FOUND.")
    @GetMapping("/{id}")
    public SubscriptionResponse getById(@PathVariable Integer id) {
        return subscriptionService.findById(id);
    }

    /**
     * POST /api/subscriptions - admin only.
     * 201 with the new subscription.
     * Errors: 400 VALIDATION_ERROR (e.g. amperage not a multiple of 5), 404 NOT_FOUND (subscriber),
     * 409 SUBSCRIBER_CLOSED, 409 DUPLICATE_METER.
     *
     * @param request subscriber, meter serial, amperage, initial reading and start date; an invalid body
     *                gives 400 VALIDATION_ERROR
     * @return the created subscription
     * @throws org.example.ishtirak.server.exception.BadRequestException 400 VALIDATION_ERROR if the
     *         amperage is not a multiple of 5
     * @throws org.example.ishtirak.server.exception.ResourceNotFoundException 404 NOT_FOUND if no
     *         subscriber has the requested id
     * @throws org.example.ishtirak.server.exception.ConflictException 409 SUBSCRIBER_CLOSED if the
     *         subscriber is closed, 409 DUPLICATE_METER if the meter serial is already registered
     */
    @Operation(summary = "Add a meter to a subscriber",
            description = "POST /api/subscriptions - admin only. 201 with the new subscription. Errors: 400 "
                    + "VALIDATION_ERROR (e.g. amperage not a multiple of 5), 404 NOT_FOUND (subscriber), 409 "
                    + "SUBSCRIBER_CLOSED, 409 DUPLICATE_METER.")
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
     *
     * @param id      id of the subscription to update
     * @param request new meter serial, amperage, initial reading and start date, with the unchanged
     *                subscriberId; an invalid body gives 400 VALIDATION_ERROR
     * @return the updated subscription
     * @throws org.example.ishtirak.server.exception.BadRequestException 400 VALIDATION_ERROR if the
     *         amperage is not a multiple of 5 or the subscriberId differs from the subscription's subscriber
     * @throws org.example.ishtirak.server.exception.ResourceNotFoundException 404 NOT_FOUND if no
     *         subscription has this id
     * @throws org.example.ishtirak.server.exception.ConflictException 409 SUBSCRIBER_CLOSED if the
     *         subscriber is closed, 409 DUPLICATE_METER if another subscription has this meter serial,
     *         409 SUBSCRIPTION_HAS_READINGS if the initial reading or start date changes while readings
     *         exist, 409 INVALID_END_DATE if the new start date is after the end date
     */
    @Operation(summary = "Update a subscription",
            description = "PUT /api/subscriptions/{id} - admin only. 200 with the updated subscription. Errors: 400 "
                    + "VALIDATION_ERROR (amperage, or a different subscriberId), 404 NOT_FOUND, 409 "
                    + "SUBSCRIBER_CLOSED, DUPLICATE_METER, SUBSCRIPTION_HAS_READINGS or INVALID_END_DATE.")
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
     *
     * @param id      id of the subscription to end
     * @param request the end date; an invalid body gives 400 VALIDATION_ERROR
     * @return the subscription with its end date
     * @throws org.example.ishtirak.server.exception.ResourceNotFoundException 404 NOT_FOUND if no
     *         subscription has this id
     * @throws org.example.ishtirak.server.exception.ConflictException 409 INVALID_END_DATE if the end
     *         date is before the start date or before the month of the last reading
     */
    @Operation(summary = "End a subscription",
            description = "PATCH /api/subscriptions/{id}/end - admin only. 200 with the subscription and its end "
                    + "date. Errors: 400 VALIDATION_ERROR, 404 NOT_FOUND, 409 INVALID_END_DATE (before the "
                    + "start date or the last reading).")
    @PatchMapping("/{id}/end")
    public SubscriptionResponse end(@PathVariable Integer id,
                                    @Valid
                                    @RequestBody
                                    SubscriptionEndRequest request) {
        return subscriptionService.end(id, request);
    }
}
