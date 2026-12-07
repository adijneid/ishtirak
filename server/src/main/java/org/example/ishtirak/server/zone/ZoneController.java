package org.example.ishtirak.server.zone;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.example.ishtirak.common.zone.ZoneRequest;
import org.example.ishtirak.common.zone.ZoneResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller for zones (areas of the network; rural zones pay an uplift).
 * Listing is open to collectors too; changes are marked @PreAuthorize.
 * Controller -> ZoneService -> ZoneRepository; the DTOs come from the common module.
 */
@RestController
@Tag(name = "Zones", description = "The areas of the network")
@RequestMapping("/api/zones")
public class ZoneController {
    private final ZoneService zoneService;

    /**
     * Creates the controller.
     *
     * @param zoneService business rules for zones
     */
    public ZoneController(ZoneService zoneService) {
        this.zoneService = zoneService;
    }

    /**
     * Readable by collectors too: they pick a zone on the readings screen (V5).
     *
     * @return all zones sorted by name, each with its number of subscribers
     */
    @Operation(summary = "List the zones",
            description = "Readable by collectors too: they pick a zone on the readings screen (V5).")
    @GetMapping
    public List<ZoneResponse> findAll() {
        return zoneService.findAll();
    }

    /**
     * POST /api/zones - admin only.
     * 201 with the new zone.
     * Errors: 400 VALIDATION_ERROR, 409 DUPLICATE_NAME.
     *
     * @param request name and rural flag of the new zone; an invalid body gives 400 VALIDATION_ERROR
     * @return the created zone
     * @throws org.example.ishtirak.server.exception.ConflictException 409 DUPLICATE_NAME if another zone
     *         has this name
     */
    @Operation(summary = "Create a zone",
            description = "POST /api/zones - admin only. 201 with the new zone. Errors: 400 VALIDATION_ERROR, 409 "
                    + "DUPLICATE_NAME.")
    @PreAuthorize("hasRole('ADMIN')")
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
     *
     * @param id      id of the zone to update
     * @param request new name and rural flag; an invalid body gives 400 VALIDATION_ERROR
     * @return the updated zone
     * @throws org.example.ishtirak.server.exception.ResourceNotFoundException 404 NOT_FOUND if no zone
     *         has this id
     * @throws org.example.ishtirak.server.exception.ConflictException 409 DUPLICATE_NAME if another zone
     *         has this name
     */
    @Operation(summary = "Update a zone",
            description = "PUT /api/zones/{id} - admin only. 200 with the updated zone. Errors: 400 "
                    + "VALIDATION_ERROR, 404 NOT_FOUND, 409 DUPLICATE_NAME.")
    @PreAuthorize("hasRole('ADMIN')")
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
     *
     * @param id id of the zone to delete
     * @throws org.example.ishtirak.server.exception.ResourceNotFoundException 404 NOT_FOUND if no zone
     *         has this id
     * @throws org.example.ishtirak.server.exception.ConflictException 409 ZONE_IN_USE if the zone still
     *         has subscribers
     */
    @Operation(summary = "Delete a zone",
            description = "DELETE /api/zones/{id} - admin only. 204 with no body. Errors: 404 NOT_FOUND, 409 "
                    + "ZONE_IN_USE (the zone still has subscribers).")
    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Integer id) {
        zoneService.delete(id);
    }
}
