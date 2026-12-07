package org.example.ishtirak.server.reading;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.example.ishtirak.common.reading.ReadingBatchRequest;
import org.example.ishtirak.common.reading.ReadingBatchResponse;
import org.example.ishtirak.common.reading.ReadingSheetRow;
import org.springframework.web.bind.annotation.*;

import java.time.YearMonth;
import java.util.List;

/**
 * REST controller for the monthly meter readings: the reading sheet of a zone and saving a batch of
 * readings. Controller -> ReadingService -> reading, subscription and invoice repositories.
 * Admin and Collector.
 */
@RestController
@Tag(name = "Readings", description = "The monthly meter reading sheet")
@RequestMapping("/api/readings")
public class ReadingController {
    private final ReadingService readingService;

    /**
     * Creates the controller with the service it delegates to.
     *
     * @param readingService business logic of the meter readings
     */
    public ReadingController(ReadingService readingService) {
        this.readingService = readingService;
    }

    /**
     * month uses the format yyyy-MM, e.g. 2026-10.
     * A missing or badly formatted month or zoneId is answered with 400 VALIDATION_ERROR before this
     * method runs.
     *
     * @param month  the month of the sheet
     * @param zoneId id of the zone
     * @return one row per subscription of the zone active in the month, with its previous reading, its
     *         current reading (null if not entered yet) and whether it is already invoiced
     * @throws org.example.ishtirak.server.exception.ResourceNotFoundException 404 NOT_FOUND if the zone
     *         does not exist
     */
    @Operation(summary = "Reading sheet of a zone for a month",
            description = "month uses the format yyyy-MM, e.g. 2026-10.")
    @GetMapping("/sheet")
    public List<ReadingSheetRow> getSheet(@RequestParam YearMonth month,
                                          @RequestParam Integer zoneId) {
        return readingService.getSheet(month, zoneId);
    }

    /**
     * POST /api/readings/batch - admin and collector.
     * 200 with the number of saved rows plus the rejected rows and warnings; a bad row does not block the others.
     * Row codes: VALIDATION_ERROR, NOT_FOUND, INACTIVE, READING_BELOW_PREVIOUS, READING_ABOVE_NEXT,
     * READING_LOCKED; warning HIGH_CONSUMPTION.
     * Errors: 400 VALIDATION_ERROR (month missing or in the future).
     * A body that fails Bean Validation (e.g. month missing) is answered with 400 VALIDATION_ERROR before
     * this method runs.
     *
     * @param request the month and the readings to save, one entry per subscription
     * @return the number of saved rows, the rejected rows with their code and the warnings
     * @throws org.example.ishtirak.server.exception.BadRequestException 400 VALIDATION_ERROR if the month
     *         is in the future
     * @throws org.example.ishtirak.server.exception.UnauthorizedException 401 UNAUTHORIZED if the call is
     *         not authenticated
     */
    @Operation(summary = "Save a batch of meter readings",
            description = "POST /api/readings/batch - admin and collector. 200 with the number of saved rows plus "
                    + "the rejected rows and warnings; a bad row does not block the others. Row codes: "
                    + "VALIDATION_ERROR, NOT_FOUND, INACTIVE, READING_BELOW_PREVIOUS, READING_ABOVE_NEXT, "
                    + "READING_LOCKED; warning HIGH_CONSUMPTION. Errors: 400 VALIDATION_ERROR (month missing or "
                    + "in the future).")
    @PostMapping("/batch")
    public ReadingBatchResponse saveBatch(
            @Valid
            @RequestBody
            ReadingBatchRequest request) {
        return readingService.saveBatch(request);
    }
}
