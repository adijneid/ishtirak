package org.example.ishtirak.server.controller;

import jakarta.validation.Valid;
import org.example.ishtirak.common.dto.PageResponse;
import org.example.ishtirak.common.dto.SubscriberDetailResponse;
import org.example.ishtirak.common.dto.SubscriberRequest;
import org.example.ishtirak.common.dto.SubscriberResponse;
import org.example.ishtirak.server.security.AdminOnly;
import org.example.ishtirak.server.service.SubscriberService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller for subscribers. Reading is open to collectors too; changes are marked @AdminOnly.
 * Controller -> SubscriberService -> SubscriberRepository; the DTOs come from the common module.
 */
@RestController
@RequestMapping("/api/subscribers")
public class SubscriberController {
    private final SubscriberService subscriberService;

    public SubscriberController(SubscriberService subscriberService) {
        this.subscriberService = subscriberService;
    }

    /**
     * GET /api/subscribers - admin and collector.
     * Optional query parameters: zoneId, status (ACTIVE or CLOSED), search, page (default 0), size (default 50).
     * 200 with one page of subscribers sorted by name, each with its balance; search matches name or phone.
     * Errors: 400 VALIDATION_ERROR (bad status, negative page, size not 1..500), 404 NOT_FOUND (unknown zone).
     */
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
     */
    @GetMapping("/{id}")
    public SubscriberDetailResponse getById(@PathVariable Integer id) {
        return subscriberService.findById(id);
    }

    /**
     * POST /api/subscribers - admin only.
     * 201 with the new ACTIVE subscriber.
     * Errors: 400 VALIDATION_ERROR, 404 NOT_FOUND (unknown zone), 409 DUPLICATE_PHONE.
     */
    @AdminOnly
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
     */
    @AdminOnly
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
     */
    @AdminOnly
    @PatchMapping("/{id}/close")
    public SubscriberResponse close(@PathVariable Integer id) {
        return subscriberService.close(id);
    }
}
