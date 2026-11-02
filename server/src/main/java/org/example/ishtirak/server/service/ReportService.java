package org.example.ishtirak.server.service;

import org.example.ishtirak.common.dto.ArrearsRow;
import org.example.ishtirak.common.dto.CashupResponse;
import org.example.ishtirak.common.dto.CashupRow;
import org.example.ishtirak.common.dto.DashboardResponse;
import org.example.ishtirak.common.dto.ZoneCollection;
import org.example.ishtirak.server.exception.ResourceNotFoundException;
import org.example.ishtirak.server.repository.InvoiceRepository;
import org.example.ishtirak.server.repository.PaymentRepository;
import org.example.ishtirak.server.repository.ZoneRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/** Admin reports, computed with SQL aggregates in InvoiceRepository. Called by ReportController. */
@Service
public class ReportService {
    private final InvoiceRepository invoiceRepository;
    private final ZoneRepository zoneRepository;
    private final PaymentRepository paymentRepository;

    public ReportService(InvoiceRepository invoiceRepository, ZoneRepository zoneRepository,
                         PaymentRepository paymentRepository) {
        this.invoiceRepository = invoiceRepository;
        this.zoneRepository = zoneRepository;
        this.paymentRepository = paymentRepository;
    }

    /**
     * Daily cash-up: for each user who received payments on the given day, the cash and transfer totals,
     * the number of payments and the receipt range; plus the day's totals. An empty day gives zeros.
     */
    @Transactional(readOnly = true)
    public CashupResponse cashup(LocalDate date) {
        List<CashupRow> rows = paymentRepository.cashupByCollector(date.atStartOfDay(), date.plusDays(1).atStartOfDay())
                .stream()
                .map(row -> {
                    BigDecimal cash = (BigDecimal) row[2];
                    BigDecimal transfer = (BigDecimal) row[3];
                    return new CashupRow(((Number) row[0]).intValue(), (String) row[1], cash, transfer,
                            cash.add(transfer), ((Number) row[4]).longValue(), (String) row[5], (String) row[6]);
                })
                .toList();
        BigDecimal cash = rows.stream().map(CashupRow::cash).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal transfer = rows.stream().map(CashupRow::transfer).reduce(BigDecimal.ZERO, BigDecimal::add);
        long payments = rows.stream().mapToLong(CashupRow::payments).sum();
        return new CashupResponse(date, cash, transfer, cash.add(transfer), payments, rows);
    }

    /** billed = non-voided invoices of the month, collected = payments on them, outstanding = billed - collected. */
    @Transactional(readOnly = true)
    public DashboardResponse dashboard(YearMonth month) {
        List<ZoneCollection> zones = invoiceRepository.collectionsByZone(month.atDay(1)).stream()
                .map(row -> new ZoneCollection(((Number) row[0]).intValue(), (String) row[1],
                        (BigDecimal) row[2], (BigDecimal) row[3]))
                .toList();
        BigDecimal billed = zones.stream().map(ZoneCollection::billed).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal collected = zones.stream().map(ZoneCollection::collected).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal rate = billed.signum() == 0 ? BigDecimal.ZERO
                : collected.multiply(new BigDecimal("100")).divide(billed, 1, RoundingMode.HALF_UP);
        long missing = invoiceRepository.countMissingReadings(month.atDay(1), month.atEndOfMonth());
        return new DashboardResponse(month, billed, collected, billed.subtract(collected), rate, missing, zones);
    }

    /**
     * Subscribers who still owe money on non-voided invoices, largest balance first; all zones when
     * zoneId is null. Throws 404 NOT_FOUND (unknown zone).
     */
    @Transactional(readOnly = true)
    public List<ArrearsRow> arrears(Integer zoneId) {
        if (zoneId != null && !zoneRepository.existsById(zoneId)) {
            throw new ResourceNotFoundException("Zone not found: " + zoneId);
        }
        return invoiceRepository.arrears(zoneId == null ? 0 : zoneId).stream()
                .map(row -> new ArrearsRow(((Number) row[0]).intValue(), (String) row[1], (String) row[2],
                        (String) row[3], ((Number) row[4]).longValue(), (BigDecimal) row[5]))
                .toList();
    }
}
