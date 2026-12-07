package org.example.ishtirak.client.service;

import org.example.ishtirak.client.api.ApiClient;
import org.example.ishtirak.client.api.GrpcClient;
import org.example.ishtirak.client.model.BillingPreview;
import org.example.ishtirak.client.model.ReadingRow;
import org.example.ishtirak.client.model.ReadingSheet;
import org.example.ishtirak.common.audit.AuditEventResponse;
import org.example.ishtirak.common.dto.PageResponse;
import org.example.ishtirak.common.invoice.InvoiceResponse;
import org.example.ishtirak.common.invoice.InvoiceStatus;
import org.example.ishtirak.common.reading.ReadingBatchResponse;
import org.example.ishtirak.common.reading.ReadingEntry;
import org.example.ishtirak.common.reading.ReadingIssue;
import org.example.ishtirak.common.reading.ReadingSheetRow;
import org.example.ishtirak.common.subscriber.SubscriberResponse;
import org.example.ishtirak.common.zone.ZoneResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The presentation logic that moved out of the controllers into the services, tested without JavaFX
 * and without a server: the client layer is replaced by small stubs.
 */
class ClientServiceTest {
    private static final YearMonth AUGUST = YearMonth.of(2026, 8);

    private final List<GrpcClient> opened = new ArrayList<>();

    @AfterEach
    void closeChannels() {
        opened.forEach(GrpcClient::shutdown);
    }

    private static ReadingSheetRow line(int subscriptionId, String current, boolean invoiced) {
        return new ReadingSheetRow(subscriptionId, 100 + subscriptionId, "Subscriber " + subscriptionId, "MTR-" + subscriptionId, 10,
                new BigDecimal("1000.0"), current == null ? null : new BigDecimal(current), invoiced);
    }

    /** A REST client that answers from memory and records what it was asked to save. */
    private static class FakeRest extends ApiClient {
        List<ReadingSheetRow> sheet = List.of();
        List<ReadingEntry> savedEntries;
        ReadingBatchResponse saveAnswer = new ReadingBatchResponse(0, List.of(), List.of());
        String askedStatus;
        String askedAuditType;
        List<InvoiceResponse> invoices = List.of();

        FakeRest() {
            super("http://localhost:1");
        }

        @Override
        public List<ReadingSheetRow> getReadingSheet(YearMonth month, int zoneId) {
            return sheet;
        }

        @Override
        public ReadingBatchResponse saveReadings(YearMonth month, List<ReadingEntry> entries) {
            savedEntries = entries;
            return saveAnswer;
        }

        @Override
        public PageResponse<SubscriberResponse> getSubscribers(Integer zoneId, String status, String search, int page, int size) {
            askedStatus = status;
            return new PageResponse<>(List.of(), page, size, 0, 0);
        }

        @Override
        public PageResponse<AuditEventResponse> getAuditEvents(String type, int page, int size) {
            askedAuditType = type;
            return new PageResponse<>(List.of(), page, size, 0, 0);
        }

        @Override
        public List<InvoiceResponse> getInvoices(YearMonth month, Integer subscriberId, String status) {
            return invoices;
        }
    }

    private GrpcClient grpcWithZones(List<ZoneResponse> zones) {
        GrpcClient grpc = new GrpcClient("localhost", 1) {
            @Override
            public List<ZoneResponse> getZones() {
                return zones;
            }
        };
        opened.add(grpc);
        return grpc;
    }

    // ---------------- readings ----------------

    @Test
    void loadingASheetCountsTheMetersAlreadyRead() {
        FakeRest rest = new FakeRest();
        rest.sheet = List.of(line(1, "1100.0", false), line(2, null, false), line(3, "1200.0", true));

        ReadingSheet sheet = new ReadingService(rest).load(AUGUST, 4);

        assertEquals(3, sheet.rows().size());
        assertEquals("2 of 3 meters read for August 2026.", sheet.summary());
        assertEquals("1100.0", sheet.rows().get(0).inputProperty().get());
        assertEquals(ReadingRow.State.LOCKED, sheet.rows().get(2).stateProperty().get());
    }

    @Test
    void collectSendsOnlyChangedRowsAndRejectsWhatIsNotANumber() {
        ReadingRow unchanged = new ReadingRow(line(1, "1100.0", false));
        ReadingRow typed = new ReadingRow(line(2, null, false));
        typed.type("1,150.5");
        ReadingRow notANumber = new ReadingRow(line(3, null, false));
        notANumber.type("abc");
        ReadingRow locked = new ReadingRow(line(4, "1300.0", true));
        locked.inputProperty().set("9999");

        ReadingService.Batch batch = new ReadingService(new FakeRest()).collect(List.of(unchanged, typed, notANumber, locked));

        assertEquals(List.of(new ReadingEntry(2, new BigDecimal("1150.5"))), batch.entries());
        assertEquals(1, batch.notNumbers().size());
        assertEquals(ReadingRow.State.REJECTED, notANumber.stateProperty().get());
        assertEquals("Not a number", notANumber.noteProperty().get());
        assertEquals(ReadingRow.State.NORMAL, typed.stateProperty().get());
    }

    @Test
    void anEmptyBatchExplainsWhy() {
        ReadingService service = new ReadingService(new FakeRest());
        ReadingRow notANumber = new ReadingRow(line(3, null, false));
        notANumber.type("abc");

        assertEquals("Nothing new to save. Type the new readings in the Current column.",
                service.collect(List.of(new ReadingRow(line(1, "1100.0", false)))).emptyMessage());
        ReadingService.Batch batch = service.collect(List.of(notANumber));
        assertTrue(batch.isEmpty());
        assertEquals("1 reading(s) are not numbers. Fix the red rows and save again.", batch.emptyMessage());
    }

    @Test
    void afterASaveRejectedRowsKeepWhatWasTypedAndWarningsAreMarked() {
        FakeRest rest = new FakeRest();
        ReadingService service = new ReadingService(rest);
        ReadingRow low = new ReadingRow(line(1, null, false));
        low.type("900");
        ReadingRow high = new ReadingRow(line(2, null, false));
        high.type("9000");
        ReadingService.Batch batch = service.collect(List.of(low, high));
        // the server saved the second reading with a warning and refused the first one
        rest.saveAnswer = new ReadingBatchResponse(1,
                List.of(new ReadingIssue(1, "READING_BELOW_PREVIOUS", "Below the previous reading")),
                List.of(new ReadingIssue(2, "HIGH_CONSUMPTION", "Unusually high consumption")));
        rest.sheet = List.of(line(1, null, false), line(2, "9000.0", false));

        ReadingSheet sheet = service.save(AUGUST, 4, batch);

        assertEquals(2, rest.savedEntries.size());
        ReadingRow first = sheet.rows().get(0);
        assertEquals(ReadingRow.State.REJECTED, first.stateProperty().get());
        assertEquals("900", first.inputProperty().get());
        assertEquals("Below the previous reading", first.noteProperty().get());
        assertEquals(ReadingRow.State.WARNING, sheet.rows().get(1).stateProperty().get());
        assertTrue(sheet.summary().startsWith("1 saved, 1 rejected, 1 warnings."));
    }

    // ---------------- billing ----------------

    @Test
    void billingPreviewSortsTheMetersOfEveryZone() {
        FakeRest rest = new FakeRest();
        rest.sheet = List.of(line(1, "1100.0", false), line(2, null, false), line(3, "1200.0", true));
        GrpcClient grpc = grpcWithZones(List.of(new ZoneResponse(1, "Koura", false, 3), new ZoneResponse(2, "Ehden", true, 3)));

        BillingPreview preview = new BillingService(rest, grpc).preview(AUGUST);

        // the same sheet is returned for both zones
        assertEquals(2, preview.ready());
        assertEquals(2, preview.invoiced());
        assertEquals(2, preview.missing().size());
        assertEquals("Koura", preview.missing().get(0).zone());
        assertEquals("2 readings ready to bill, 2 already invoiced, 2 meters without a reading.", preview.summary());
    }

    // ---------------- subscribers and invoices ----------------

    @Test
    void theStatusFilterIsTranslatedForTheApi() {
        FakeRest rest = new FakeRest();
        SubscriberService service = new SubscriberService(rest);

        service.search(null, "All statuses", "", 0);
        assertNull(rest.askedStatus);
        service.search(null, "Closed", "", 0);
        assertEquals("CLOSED", rest.askedStatus);
        service.searchActive("georges");
        assertEquals("ACTIVE", rest.askedStatus);
    }

    @Test
    void thePaymentCounterOnlyOffersInvoicesThatCanStillBePaid() {
        FakeRest rest = new FakeRest();
        rest.invoices = List.of(invoice(1, InvoiceStatus.PAID), invoice(2, InvoiceStatus.UNPAID),
                invoice(3, InvoiceStatus.PARTIAL), invoice(4, InvoiceStatus.VOID));

        List<InvoiceResponse> open = new InvoiceService(rest, grpcWithZones(List.of())).openOfSubscriber(7);

        assertEquals(List.of(2, 3), open.stream().map(InvoiceResponse::id).toList());
    }

    // ---------------- audit log ----------------

    @Test
    void auditEventsAreDescribedInPlainSentences() {
        AuditEventResponse payment = new AuditEventResponse(1L, "PAYMENT_RECORDED", "collector", null, null,
                Map.of("receiptNo", "RC202611-000012", "amount", 100000, "method", "CASH", "invoiceId", 46, "newBalance", 250000));
        AuditEventResponse voided = new AuditEventResponse(2L, "INVOICE_VOIDED", "admin", null, null,
                Map.of("invoiceId", 46, "amountDue", 350000, "reason", "Wrong reading"));
        AuditEventResponse run = new AuditEventResponse(3L, "BILLING_RUN_COMPLETED", "admin", null, null,
                Map.of("month", "2026-10", "created", 11, "skipped", 0, "missingReadings", 8, "totalBilled", 26790200));

        assertEquals("Receipt RC202611-000012: 100,000 LBP in cash on invoice 46, 250,000 LBP still owed",
                AuditService.describe(payment));
        assertEquals("Invoice 46 (350,000 LBP) voided. Reason: Wrong reading", AuditService.describe(voided));
        assertEquals("October 2026: 11 invoices created (26,790,200 LBP), 0 already invoiced, 8 meters without a reading",
                AuditService.describe(run));
        assertEquals("Payment recorded", AuditService.typeLabel("PAYMENT_RECORDED"));
        assertEquals("SOMETHING_NEW", AuditService.typeLabel("SOMETHING_NEW"));
    }

    @Test
    void theAuditFilterIsTranslatedForTheApi() {
        FakeRest rest = new FakeRest();
        AuditService service = new AuditService(rest);

        service.list(AuditService.ALL_EVENTS, 0);
        assertNull(rest.askedAuditType);
        service.list("Invoice voided", 2);
        assertEquals("INVOICE_VOIDED", rest.askedAuditType);
        assertEquals(List.of("All events", "Payment recorded", "Invoice voided", "Billing run completed"), AuditService.filters());
    }

    private static InvoiceResponse invoice(int id, InvoiceStatus status) {
        return new InvoiceResponse(id, 7, "Georges Haddad", "Koura", AUGUST, "MTR-1", new BigDecimal("100.0"),
                new BigDecimal("5000000"), BigDecimal.ZERO, new BigDecimal("5000000"), status, null, null);
    }
}
