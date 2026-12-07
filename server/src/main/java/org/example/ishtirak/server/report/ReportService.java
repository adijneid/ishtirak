package org.example.ishtirak.server.report;

import org.example.ishtirak.common.report.ArrearsRow;
import org.example.ishtirak.common.report.CashupResponse;
import org.example.ishtirak.common.report.CashupRow;
import org.example.ishtirak.common.report.DashboardResponse;
import org.example.ishtirak.common.report.ZoneCollection;
import org.example.ishtirak.server.exception.ResourceNotFoundException;
import org.example.ishtirak.server.invoice.InvoiceRepository;
import org.example.ishtirak.server.payment.PaymentRepository;
import org.example.ishtirak.server.zone.ZoneRepository;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;

/** Admin reports, computed with SQL aggregates in InvoiceRepository. Called by ReportController. */
@Service
public class ReportService {
    private final InvoiceRepository invoiceRepository;
    private final ZoneRepository zoneRepository;
    private final PaymentRepository paymentRepository;

    private final Executor reportExecutor;

    /**
     * Creates the service.
     *
     * @param invoiceRepository SQL aggregates for the dashboard and the arrears list
     * @param zoneRepository    used to check that a zone exists
     * @param paymentRepository SQL aggregate for the daily cash-up
     * @param reportExecutor    thread pool that runs the dashboard queries in parallel (see AsyncConfig)
     */
    public ReportService(InvoiceRepository invoiceRepository, ZoneRepository zoneRepository,
                         PaymentRepository paymentRepository,
                         @Qualifier("reportExecutor") Executor reportExecutor) {
        this.invoiceRepository = invoiceRepository;
        this.zoneRepository = zoneRepository;
        this.paymentRepository = paymentRepository;
        this.reportExecutor = reportExecutor;
    }

    /**
     * Daily cash-up: for each user who received payments on the given day, the cash and transfer totals,
     * the number of payments and the receipt range; plus the day's totals. An empty day gives zeros.
     *
     * @param date the day to report
     * @return the day's totals and one row per user who received payments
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

    /**
     * billed = non-voided invoices of the month, collected = payments on them, outstanding = billed - collected.
     * <p>
     * Concurrent feature: the dashboard is built from two independent queries (the amounts per zone and
     * the count of missing readings). They run in parallel on the report thread pool (see AsyncConfig)
     * and are combined when both are done, so the answer takes as long as the slower query, not the sum.
     * The method is deliberately not @Transactional: a transaction is bound to one thread, so it would
     * only hold a third connection idle while the two worker threads use their own.
     *
     * @param month the billing month to report
     * @return the amounts and the collection rate (percent, one decimal) of the month, in total and per
     *         zone, plus the number of missing readings; the rate is 0 when nothing was billed
     * @throws RuntimeException    the failure of one of the two queries (for example a database access
     *                             error), rethrown as it was thrown on the worker thread
     * @throws CompletionException if a query fails with something other than a RuntimeException
     */
    public DashboardResponse dashboard(YearMonth month) {
        CompletableFuture<List<ZoneCollection>> zonesQuery = CompletableFuture.supplyAsync(
                () -> invoiceRepository.collectionsByZone(month.atDay(1)).stream()
                        .map(row -> new ZoneCollection(((Number) row[0]).intValue(), (String) row[1],
                                (BigDecimal) row[2], (BigDecimal) row[3]))
                        .toList(),
                reportExecutor);
        CompletableFuture<Long> missingQuery = CompletableFuture.supplyAsync(
                () -> invoiceRepository.countMissingReadings(month.atDay(1), month.atEndOfMonth()),
                reportExecutor);

        try {
            return zonesQuery.thenCombine(missingQuery, (zones, missing) -> {
                BigDecimal billed = zones.stream().map(ZoneCollection::billed).reduce(BigDecimal.ZERO, BigDecimal::add);
                BigDecimal collected = zones.stream().map(ZoneCollection::collected).reduce(BigDecimal.ZERO, BigDecimal::add);
                BigDecimal rate = billed.signum() == 0 ? BigDecimal.ZERO
                        : collected.multiply(new BigDecimal("100")).divide(billed, 1, RoundingMode.HALF_UP);
                return new DashboardResponse(month, billed, collected, billed.subtract(collected), rate, missing, zones);
            }).join();
        } catch (CompletionException e) {
            // join() wraps the failure of a query; rethrow the real one so the error handlers recognise it
            if (e.getCause() instanceof RuntimeException cause) {
                throw cause;
            }
            throw e;
        }
    }

    /**
     * Subscribers who still owe money on non-voided invoices, largest balance first; all zones when
     * zoneId is null.
     *
     * @param zoneId only subscribers of this zone; null for all zones
     * @return one row per subscriber who owes money, with the number of unpaid invoices and the balance
     * @throws ResourceNotFoundException 404 NOT_FOUND if zoneId is given and no zone has this id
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
