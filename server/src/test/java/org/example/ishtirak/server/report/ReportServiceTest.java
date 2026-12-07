package org.example.ishtirak.server.report;

import org.example.ishtirak.common.report.ArrearsRow;
import org.example.ishtirak.common.report.DashboardResponse;
import org.example.ishtirak.server.config.AsyncConfig;
import org.example.ishtirak.server.exception.ResourceNotFoundException;
import org.example.ishtirak.server.invoice.InvoiceRepository;
import org.example.ishtirak.server.payment.PaymentRepository;
import org.example.ishtirak.server.zone.ZoneRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit test of ReportService with Mockito: the repositories are mocks, so no database is needed and
 * the test can observe on which threads the queries of the dashboard run.
 */
@ExtendWith(MockitoExtension.class)
class ReportServiceTest {
    private static final YearMonth AUGUST = YearMonth.of(2026, 8);

    @Mock
    private InvoiceRepository invoiceRepository;
    @Mock
    private ZoneRepository zoneRepository;
    @Mock
    private PaymentRepository paymentRepository;

    private ThreadPoolTaskExecutor executor;
    private ReportService service;

    @BeforeEach
    void setUp() {
        executor = new AsyncConfig().reportExecutor();
        executor.initialize();
        service = new ReportService(invoiceRepository, zoneRepository, paymentRepository, executor);
    }

    @AfterEach
    void tearDown() {
        executor.shutdown();
    }

    private static List<Object[]> rows(Object[]... rows) {
        return new ArrayList<>(List.of(rows));
    }

    @Test
    void dashboardCombinesTheTwoQueries() {
        when(invoiceRepository.collectionsByZone(LocalDate.of(2026, 8, 1))).thenReturn(rows(
                new Object[]{1, "Zgharta Center", new BigDecimal("3000000"), new BigDecimal("1500000")},
                new Object[]{2, "Ehden", new BigDecimal("1000000"), new BigDecimal("500000")}));
        when(invoiceRepository.countMissingReadings(LocalDate.of(2026, 8, 1), LocalDate.of(2026, 8, 31))).thenReturn(3L);

        DashboardResponse dashboard = service.dashboard(AUGUST);

        assertEquals(new BigDecimal("4000000"), dashboard.billed());
        assertEquals(new BigDecimal("2000000"), dashboard.collected());
        assertEquals(new BigDecimal("2000000"), dashboard.outstanding());
        assertEquals(new BigDecimal("50.0"), dashboard.collectionRate());
        assertEquals(3, dashboard.missingReadings());
        assertEquals(2, dashboard.zones().size());
    }

    @Test
    void dashboardWithoutInvoicesHasAZeroRateInsteadOfDividingByZero() {
        when(invoiceRepository.collectionsByZone(any())).thenReturn(rows());
        when(invoiceRepository.countMissingReadings(any(), any())).thenReturn(0L);

        assertEquals(BigDecimal.ZERO, service.dashboard(AUGUST).collectionRate());
    }

    @Test
    void dashboardQueriesRunInParallelOnTheReportPool() {
        // each query waits for the other one at the barrier: this only succeeds if both are running
        // at the same time on two different threads; sequential execution would time out
        CyclicBarrier bothRunning = new CyclicBarrier(2);
        AtomicReference<String> zonesThread = new AtomicReference<>();
        AtomicReference<String> missingThread = new AtomicReference<>();
        when(invoiceRepository.collectionsByZone(any())).thenAnswer(call -> {
            zonesThread.set(Thread.currentThread().getName());
            bothRunning.await(5, TimeUnit.SECONDS);
            return rows();
        });
        when(invoiceRepository.countMissingReadings(any(), any())).thenAnswer(call -> {
            missingThread.set(Thread.currentThread().getName());
            bothRunning.await(5, TimeUnit.SECONDS);
            return 0L;
        });

        service.dashboard(AUGUST);

        assertTrue(zonesThread.get().startsWith("report-"), zonesThread.get());
        assertTrue(missingThread.get().startsWith("report-"), missingThread.get());
        assertNotEquals(zonesThread.get(), missingThread.get(), "the two queries must use two threads");
    }

    @Test
    void aFailingQueryIsRethrownAsItself() {
        when(invoiceRepository.collectionsByZone(any())).thenThrow(new IllegalStateException("database is down"));
        when(invoiceRepository.countMissingReadings(any(), any())).thenReturn(0L);

        // not wrapped in a CompletionException, so GlobalExceptionHandler sees the real error
        IllegalStateException error = assertThrows(IllegalStateException.class, () -> service.dashboard(AUGUST));
        assertEquals("database is down", error.getMessage());
    }

    @Test
    void arrearsOfAnUnknownZoneIsNotFoundAndRunsNoQuery() {
        when(zoneRepository.existsById(99)).thenReturn(false);

        assertThrows(ResourceNotFoundException.class, () -> service.arrears(99));
        verify(invoiceRepository, never()).arrears(anyInt());
    }

    @Test
    void arrearsOfAllZonesAsksTheRepositoryForZoneZero() {
        when(invoiceRepository.arrears(0)).thenReturn(rows(
                new Object[]{7, "Georges Haddad", "03 111 201", "Zgharta Center", 2L, new BigDecimal("750000")}));

        List<ArrearsRow> arrears = service.arrears(null);

        assertEquals(1, arrears.size());
        assertEquals("Georges Haddad", arrears.get(0).subscriber());
        assertEquals(new BigDecimal("750000"), arrears.get(0).balance());
        verify(zoneRepository, never()).existsById(any());
    }
}
