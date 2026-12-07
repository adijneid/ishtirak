package org.example.ishtirak.server.report;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.example.ishtirak.common.report.ArrearsRow;
import org.example.ishtirak.common.report.CashupResponse;
import org.example.ishtirak.common.report.DashboardResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/**
 * REST controller for the admin reports: monthly dashboard and arrears list.
 * The whole class is marked @PreAuthorize, so a COLLECTOR gets 403 FORBIDDEN.
 * Controller -> ReportService -> InvoiceRepository (SQL aggregates).
 */
@RestController
@Tag(name = "Reports", description = "Dashboard, arrears and daily cash-up (administrator)")
@RequestMapping("/api/reports")
@PreAuthorize("hasRole('ADMIN')")
public class ReportController {
    private final ReportService reportService;

    /**
     * Creates the controller.
     *
     * @param reportService computes the reports
     */
    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    /**
     * GET /api/reports/dashboard?month=yyyy-MM - admin only.
     * 200 with billed, collected and outstanding amounts and the collection rate of the month,
     * in total and per zone, plus the number of missing readings.
     * Errors: 400 VALIDATION_ERROR (month missing or not yyyy-MM).
     *
     * @param month the billing month, yyyy-MM; a missing or badly formatted value gives 400 VALIDATION_ERROR
     * @return the dashboard of the month; zeros if nothing was billed
     */
    @Operation(summary = "Monthly dashboard",
            description = "GET /api/reports/dashboard?month=yyyy-MM - admin only. 200 with billed, collected and "
                    + "outstanding amounts and the collection rate of the month, in total and per zone, plus "
                    + "the number of missing readings. Errors: 400 VALIDATION_ERROR (month missing or not "
                    + "yyyy-MM).")
    @GetMapping("/dashboard")
    public DashboardResponse dashboard(@RequestParam YearMonth month) {
        return reportService.dashboard(month);
    }

    /**
     * GET /api/reports/arrears?zoneId= - admin only; zoneId is optional (all zones when absent).
     * 200 with the subscribers who still owe money, largest balance first.
     * Errors: 404 NOT_FOUND (unknown zone).
     *
     * @param zoneId only subscribers of this zone; null for all zones
     * @return one row per subscriber who owes money, largest balance first
     * @throws org.example.ishtirak.server.exception.ResourceNotFoundException 404 NOT_FOUND if zoneId is
     *         given and no zone has this id
     */
    @Operation(summary = "Subscribers who still owe money",
            description = "GET /api/reports/arrears?zoneId= - admin only; zoneId is optional (all zones when "
                    + "absent). 200 with the subscribers who still owe money, largest balance first. Errors: "
                    + "404 NOT_FOUND (unknown zone).")
    @GetMapping("/arrears")
    public List<ArrearsRow> arrears(@RequestParam(required = false) Integer zoneId) {
        return reportService.arrears(zoneId);
    }

    /**
     * GET /api/reports/cashup?date=yyyy-MM-dd - admin only.
     * 200 with the day's cash and transfer totals per collector, payment counts and receipt ranges,
     * so the operator can check the cash each collector hands over.
     * Errors: 400 VALIDATION_ERROR (date missing or not yyyy-MM-dd).
     *
     * @param date the day, yyyy-MM-dd; a missing or badly formatted value gives 400 VALIDATION_ERROR
     * @return the cash-up of the day; zeros and no rows if no payment was received
     */
    @Operation(summary = "Daily cash-up per collector",
            description = "GET /api/reports/cashup?date=yyyy-MM-dd - admin only. 200 with the day's cash and "
                    + "transfer totals per collector, payment counts and receipt ranges, so the operator can "
                    + "check the cash each collector hands over. Errors: 400 VALIDATION_ERROR (date missing or "
                    + "not yyyy-MM-dd).")
    @GetMapping("/cashup")
    public CashupResponse cashup(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return reportService.cashup(date);
    }
}
