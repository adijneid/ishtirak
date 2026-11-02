package org.example.ishtirak.server.controller;

import jakarta.validation.Valid;
import org.example.ishtirak.common.dto.TariffRequest;
import org.example.ishtirak.common.dto.TariffResponse;
import org.example.ishtirak.server.security.AdminOnly;
import org.example.ishtirak.server.service.TariffService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller for the monthly tariffs set by the ministry.
 * The whole class is marked @AdminOnly, so a COLLECTOR gets 403 FORBIDDEN.
 * Controller -> TariffService -> TariffMonthRepository; the DTOs come from the common module.
 */
@RestController
@RequestMapping("/api/tariffs")
@AdminOnly
public class TariffController {
    private final TariffService tariffService;

    public TariffController(TariffService tariffService) {
        this.tariffService = tariffService;
    }

    /**
     * GET /api/tariffs - admin only.
     * 200 with every tariff, newest month first, each flagged locked when its month is already invoiced.
     */
    @GetMapping
    public List<TariffResponse> findAll() {
        return tariffService.findAll();
    }

    /**
     * POST /api/tariffs - admin only.
     * 201 with the new tariff.
     * Errors: 400 VALIDATION_ERROR, 409 DUPLICATE_MONTH.
     */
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
     */
    @PutMapping("/{id}")
    public TariffResponse update(@PathVariable Integer id,
                                 @Valid
                                 @RequestBody
                                 TariffRequest request) {
        return tariffService.update(id, request);
    }
}
