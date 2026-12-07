package org.example.ishtirak.server.tariff;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.example.ishtirak.common.tariff.TariffRequest;
import org.example.ishtirak.common.tariff.TariffResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller for the monthly tariffs set by the ministry.
 * The whole class is marked @PreAuthorize, so a COLLECTOR gets 403 FORBIDDEN.
 * Controller -> TariffService -> TariffMonthRepository; the DTOs come from the common module.
 */
@RestController
@Tag(name = "Tariffs", description = "The ministry tariff of each month (administrator)")
@RequestMapping("/api/tariffs")
@PreAuthorize("hasRole('ADMIN')")
public class TariffController {
    private final TariffService tariffService;

    /**
     * Creates the controller.
     *
     * @param tariffService business rules for the monthly tariffs
     */
    public TariffController(TariffService tariffService) {
        this.tariffService = tariffService;
    }

    /**
     * GET /api/tariffs - admin only.
     * 200 with every tariff, newest month first, each flagged locked when its month is already invoiced.
     *
     * @return all tariffs, newest month first
     */
    @Operation(summary = "List the monthly tariffs",
            description = "GET /api/tariffs - admin only. 200 with every tariff, newest month first, each flagged "
                    + "locked when its month is already invoiced.")
    @GetMapping
    public List<TariffResponse> findAll() {
        return tariffService.findAll();
    }

    /**
     * POST /api/tariffs - admin only.
     * 201 with the new tariff.
     * Errors: 400 VALIDATION_ERROR, 409 DUPLICATE_MONTH.
     *
     * @param request month and prices of the new tariff; an invalid body gives 400 VALIDATION_ERROR
     * @return the created tariff, not locked
     * @throws org.example.ishtirak.server.exception.ConflictException 409 DUPLICATE_MONTH if the month
     *         already has a tariff
     */
    @Operation(summary = "Create the tariff of a month",
            description = "POST /api/tariffs - admin only. 201 with the new tariff. Errors: 400 VALIDATION_ERROR, "
                    + "409 DUPLICATE_MONTH.")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TariffResponse create(
            @Valid
            @RequestBody
            TariffRequest request) {
        return tariffService.create(request);
    }

    /**
     * PUT /api/tariffs/{id} - admin only.
     * 200 with the updated tariff.
     * Errors: 400 VALIDATION_ERROR, 404 NOT_FOUND, 409 TARIFF_LOCKED (month already invoiced), 409 DUPLICATE_MONTH.
     *
     * @param id      id of the tariff to update
     * @param request new month and prices; an invalid body gives 400 VALIDATION_ERROR
     * @return the updated tariff, not locked
     * @throws org.example.ishtirak.server.exception.ResourceNotFoundException 404 NOT_FOUND if no tariff
     *         has this id
     * @throws org.example.ishtirak.server.exception.ConflictException 409 TARIFF_LOCKED if the tariff's
     *         month or the requested month is already invoiced, 409 DUPLICATE_MONTH if the requested month
     *         already has another tariff
     */
    @Operation(summary = "Update a tariff",
            description = "PUT /api/tariffs/{id} - admin only. 200 with the updated tariff. Errors: 400 "
                    + "VALIDATION_ERROR, 404 NOT_FOUND, 409 TARIFF_LOCKED (month already invoiced), 409 "
                    + "DUPLICATE_MONTH.")
    @PutMapping("/{id}")
    public TariffResponse update(@PathVariable Integer id,
                                 @Valid
                                 @RequestBody
                                 TariffRequest request) {
        return tariffService.update(id, request);
    }
}
