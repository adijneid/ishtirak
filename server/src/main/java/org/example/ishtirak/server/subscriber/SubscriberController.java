package org.example.ishtirak.server.subscriber;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.example.ishtirak.common.dto.PageResponse;
import org.example.ishtirak.common.subscriber.SubscriberDetailResponse;
import org.example.ishtirak.common.subscriber.SubscriberRequest;
import org.example.ishtirak.common.subscriber.SubscriberResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller for subscribers. Reading is open to collectors too; changes are marked @PreAuthorize.
 * Controller -> SubscriberService -> SubscriberRepository; the DTOs come from the common module.
 */
@RestController
@Tag(name = "Subscribers", description = "The households and shops that buy generator power")
@RequestMapping("/api/subscribers")
public class SubscriberController {
    private final SubscriberService subscriberService;

    /**
     * Creates the controller.
     *
     * @param subscriberService business rules for subscribers
     */
    public SubscriberController(SubscriberService subscriberService) {
        this.subscriberService = subscriberService;
    }

    /**
     * GET /api/subscribers - admin and collector.
     * Optional query parameters: zoneId, status (ACTIVE or CLOSED), search, page (default 0), size (default 50).
     * 200 with one page of subscribers sorted by name, each with its balance; search matches name or phone.
     * Errors: 400 VALIDATION_ERROR (bad status, negative page, size not 1..500), 404 NOT_FOUND (unknown zone).
     *
     * @param zoneId only subscribers of this zone; null for all zones
     * @param status ACTIVE or CLOSED (case-insensitive); null or blank for both
     * @param search text looked for in the name or the phone; null or blank for no search
     * @param page   zero-based page number
     * @param size   number of subscribers per page, 1 to 500
     * @return the requested page with the total number of subscribers and pages
     * @throws org.example.ishtirak.server.exception.BadRequestException 400 VALIDATION_ERROR if status is
     *         not ACTIVE or CLOSED, page is negative or size is not between 1 and 500
     * @throws org.example.ishtirak.server.exception.ResourceNotFoundException 404 NOT_FOUND if zoneId is
     *         given and no zone has this id
     */
    @Operation(summary = "Search subscribers (paged)",
            description = "GET /api/subscribers - admin and collector. Optional query parameters: zoneId, status "
                    + "(ACTIVE or CLOSED), search, page (default 0), size (default 50). 200 with one page of "
                    + "subscribers sorted by name, each with its balance; search matches name or phone. Errors: "
                    + "400 VALIDATION_ERROR (bad status, negative page, size not 1..500), 404 NOT_FOUND "
                    + "(unknown zone).")
    @GetMapping
    public PageResponse<SubscriberResponse> getAll(@RequestParam(required = false) Integer zoneId,
                                                   @RequestParam(required = false) String status,
                                                   @RequestParam(required = false) String search,
                                                   @RequestParam(defaultValue = "0") int page,
                                                   @RequestParam(defaultValue = "50") int size) {
        return subscriberService.findAll(zoneId, status, search, page, size);
    }

    /**
     * GET /api/subscribers/{id} - admin and collector.
     * 200 with the subscriber, its balance and all its subscriptions (V4 Subscriber Details).
     * Errors: 404 NOT_FOUND.
     *
     * @param id id of the subscriber
     * @return the subscriber with its balance and its subscriptions, oldest first
     * @throws org.example.ishtirak.server.exception.ResourceNotFoundException 404 NOT_FOUND if no
     *         subscriber has this id
     */
    @Operation(summary = "Get a subscriber with balance and subscriptions",
            description = "GET /api/subscribers/{id} - admin and collector. 200 with the subscriber, its balance "
                    + "and all its subscriptions (V4 Subscriber Details). Errors: 404 NOT_FOUND.")
    @GetMapping("/{id}")
    public SubscriberDetailResponse getById(@PathVariable Integer id) {
        return subscriberService.findById(id);
    }

    /**
     * POST /api/subscribers - admin only.
     * 201 with the new ACTIVE subscriber.
     * Errors: 400 VALIDATION_ERROR, 404 NOT_FOUND (unknown zone), 409 DUPLICATE_PHONE.
     *
     * @param request name, phone, address and zone of the new subscriber; an invalid body gives
     *                400 VALIDATION_ERROR
     * @return the created subscriber, with a balance of 0
     * @throws org.example.ishtirak.server.exception.ResourceNotFoundException 404 NOT_FOUND if no zone
     *         has the requested id
     * @throws org.example.ishtirak.server.exception.ConflictException 409 DUPLICATE_PHONE if another
     *         subscriber uses this phone
     */
    @Operation(summary = "Create a subscriber",
            description = "POST /api/subscribers - admin only. 201 with the new ACTIVE subscriber. Errors: 400 "
                    + "VALIDATION_ERROR, 404 NOT_FOUND (unknown zone), 409 DUPLICATE_PHONE.")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SubscriberResponse create(
            @Valid
            @RequestBody
            SubscriberRequest request) {
        return subscriberService.create(request);
    }

    /**
     * PUT /api/subscribers/{id} - admin only.
     * 200 with the updated subscriber.
     * Errors: 400 VALIDATION_ERROR, 404 NOT_FOUND (subscriber or zone), 409 DUPLICATE_PHONE.
     *
     * @param id      id of the subscriber to update
     * @param request new name, phone, address and zone; an invalid body gives 400 VALIDATION_ERROR
     * @return the updated subscriber with its balance
     * @throws org.example.ishtirak.server.exception.ResourceNotFoundException 404 NOT_FOUND if no
     *         subscriber has this id or no zone has the requested id
     * @throws org.example.ishtirak.server.exception.ConflictException 409 DUPLICATE_PHONE if another
     *         subscriber uses this phone
     */
    @Operation(summary = "Update a subscriber",
            description = "PUT /api/subscribers/{id} - admin only. 200 with the updated subscriber. Errors: 400 "
                    + "VALIDATION_ERROR, 404 NOT_FOUND (subscriber or zone), 409 DUPLICATE_PHONE.")
    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}")
    public SubscriberResponse update(@PathVariable Integer id,
                                     @Valid
                                     @RequestBody
                                     SubscriberRequest request) {
        return subscriberService.update(id, request);
    }

    /**
     * PATCH /api/subscribers/{id}/close - admin only.
     * 200 with the subscriber, now CLOSED.
     * Errors: 404 NOT_FOUND, 409 HAS_OPEN_ITEMS (an active subscription or an unpaid balance remains).
     *
     * @param id id of the subscriber to close
     * @return the closed subscriber with its balance
     * @throws org.example.ishtirak.server.exception.ResourceNotFoundException 404 NOT_FOUND if no
     *         subscriber has this id
     * @throws org.example.ishtirak.server.exception.ConflictException 409 HAS_OPEN_ITEMS if a subscription
     *         is still active or the subscriber still owes money
     */
    @Operation(summary = "Close a subscriber",
            description = "PATCH /api/subscribers/{id}/close - admin only. 200 with the subscriber, now CLOSED. "
                    + "Errors: 404 NOT_FOUND, 409 HAS_OPEN_ITEMS (an active subscription or an unpaid balance "
                    + "remains).")
    @PreAuthorize("hasRole('ADMIN')")
    @PatchMapping("/{id}/close")
    public SubscriberResponse close(@PathVariable Integer id) {
        return subscriberService.close(id);
    }
}
