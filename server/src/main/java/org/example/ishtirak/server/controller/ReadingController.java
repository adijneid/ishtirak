package org.example.ishtirak.server.controller;

import jakarta.validation.Valid;
import org.example.ishtirak.common.dto.ReadingBatchRequest;
import org.example.ishtirak.common.dto.ReadingBatchResponse;
import org.example.ishtirak.common.dto.ReadingSheetRow;
import org.example.ishtirak.server.service.ReadingService;
import org.springframework.web.bind.annotation.*;

import java.time.YearMonth;
import java.util.List;

/** Admin and Collector. */
@RestController
@RequestMapping("/api/readings")
public class ReadingController {
    private final ReadingService readingService;

    public ReadingController(ReadingService readingService) {
        this.readingService = readingService;
    }

    /** month uses the format yyyy-MM, e.g. 2026-10. */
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
     */
    @PostMapping("/batch")
    public ReadingBatchResponse saveBatch(
            @Valid
            @RequestBody
            ReadingBatchRequest request) {
        return readingService.saveBatch(request);
    }
}
