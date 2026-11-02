package org.example.ishtirak.server.controller;

import jakarta.validation.Valid;
import org.example.ishtirak.common.dto.ZoneRequest;
import org.example.ishtirak.common.dto.ZoneResponse;
import org.example.ishtirak.server.security.AdminOnly;
import org.example.ishtirak.server.service.ZoneService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller for zones (areas of the network; rural zones pay an uplift).
 * Listing is open to collectors too; changes are marked @AdminOnly.
 * Controller -> ZoneService -> ZoneRepository; the DTOs come from the common module.
 */
@RestController
@RequestMapping("/api/zones")
public class ZoneController {
    private final ZoneService zoneService;

    public ZoneController(ZoneService zoneService) {
        this.zoneService = zoneService;
    }

    /** Readable by collectors too: they pick a zone on the readings screen (V5). */
    @GetMapping
    public List<ZoneResponse> findAll() {
        return zoneService.findAll();
    }

    /**
     * POST /api/zones - admin only.
     * 201 with the new zone.
     * Errors: 400 VALIDATION_ERROR, 409 DUPLICATE_NAME.
     */
    @AdminOnly
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ZoneResponse create(
            @Valid
            @RequestBody
            ZoneRequest request) {
        return zoneService.create(request);
    }

    /**
     * PUT /api/zones/{id} - admin only.
     * 200 with the updated zone.
     * Errors: 400 VALIDATION_ERROR, 404 NOT_FOUND, 409 DUPLICATE_NAME.
     */
    @AdminOnly
    @PutMapping("/{id}")
    public ZoneResponse update(@PathVariable Integer id,
                               @Valid
                               @RequestBody
                               ZoneRequest request) {
        return zoneService.update(id, request);
    }

    /**
     * DELETE /api/zones/{id} - admin only.
     * 204 with no body.
     * Errors: 404 NOT_FOUND, 409 ZONE_IN_USE (the zone still has subscribers).
     */
    @AdminOnly
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Integer id) {
        zoneService.delete(id);
    }
}
