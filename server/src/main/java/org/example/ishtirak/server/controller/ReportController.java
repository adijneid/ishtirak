package org.example.ishtirak.server.controller;

import org.example.ishtirak.common.dto.ArrearsRow;
import org.example.ishtirak.common.dto.CashupResponse;
import org.example.ishtirak.common.dto.DashboardResponse;
import org.example.ishtirak.server.security.AdminOnly;
import org.example.ishtirak.server.service.ReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/**
 * REST controller for the admin reports: monthly dashboard and arrears list.
 * The whole class is marked @AdminOnly, so a COLLECTOR gets 403 FORBIDDEN.
 * Controller -> ReportService -> InvoiceRepository (SQL aggregates).
 */
@RestController
@RequestMapping("/api/reports")
@AdminOnly
public class ReportController {
    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    /**
     * GET /api/reports/dashboard?month=yyyy-MM - admin only.
     * 200 with billed, collected and outstanding amounts and the collection rate of the month,
     * in total and per zone, plus the number of missing readings.
     * Errors: 400 VALIDATION_ERROR (month missing or not yyyy-MM).
     */
    @GetMapping("/dashboard")
    public DashboardResponse dashboard(@RequestParam YearMonth month) {
        return reportService.dashboard(month);
    }

    /**
     * GET /api/reports/arrears?zoneId= - admin only; zoneId is optional (all zones when absent).
     * 200 with the subscribers who still owe money, largest balance first.
     * Errors: 404 NOT_FOUND (unknown zone).
     */
    @GetMapping("/arrears")
    public List<ArrearsRow> arrears(@RequestParam(required = false) Integer zoneId) {
        return reportService.arrears(zoneId);
    }

    /**
     * GET /api/reports/cashup?date=yyyy-MM-dd - admin only.
     * 200 with the day's cash and transfer totals per collector, payment counts and receipt ranges,
     * so the operator can check the cash each collector hands over.
     * Errors: 400 VALIDATION_ERROR (date missing or not yyyy-MM-dd).
     */
    @GetMapping("/cashup")
    public CashupResponse cashup(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return reportService.cashup(date);
    }
}
