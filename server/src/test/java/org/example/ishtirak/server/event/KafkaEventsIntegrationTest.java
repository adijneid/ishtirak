package org.example.ishtirak.server.event;

import org.example.ishtirak.server.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The whole Kafka path against a real broker started inside the test (EmbeddedKafka, no Docker needed):
 * a business action over REST -> the producer publishes the domain event after the commit -> the audit
 * consumer receives it from the topic and stores it in audit_event.
 */
@EmbeddedKafka(partitions = 1, topics = {"ishtirak.payment-recorded", "ishtirak.invoice-voided",
        "ishtirak.billing-run-completed"})
@TestPropertySource(properties = {
        "ishtirak.kafka.enabled=true",
        "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}",
        "spring.kafka.consumer.auto-offset-reset=earliest"})
@DirtiesContext
class KafkaEventsIntegrationTest extends IntegrationTestBase {

    @Autowired
    private AuditService auditService;

    /** The consumer works on its own threads, so the test waits for the rows instead of expecting them at once. */
    private List<Map<String, Object>> awaitAudit(int expected) {
        Supplier<List<Map<String, Object>>> rows = () -> jdbc.queryForList(
                "SELECT event_type, topic, actor, payload FROM audit_event ORDER BY audit_id");
        long deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        while (rows.get().size() < expected && System.nanoTime() < deadline) {
            try {
                Thread.sleep(200);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        return rows.get();
    }

    private int invoiceReadyToPay() {
        int zone = createZone("Koura", false);
        int subscriber = createSubscriber("Georges Haddad", "03111222", zone);
        int subscription = createSubscription(subscriber, "MTR-1", 10, "1000.0", "2026-08-01");
        createTariff("2026-08", 44719);
        assertEquals(200, saveReading(adminToken, "2026-08", subscription, "1100.0").status());
        assertEquals(200, runBilling("2026-08").status());
        return invoicesOf(subscriber).get(0).get("id").asInt();
    }

    @Test
    void billingRunAndPaymentArePublishedAndStoredByTheAuditConsumer() {
        int invoice = invoiceReadyToPay();
        assertEquals(201, post("/api/invoices/" + invoice + "/payments", collectorToken,
                "{\"amount\":100000,\"method\":\"CASH\"}").status());

        List<Map<String, Object>> audit = awaitAudit(2);

        assertEquals(2, audit.size(), () -> "audit trail: " + audit);
        Map<String, Object> run = audit.stream().filter(r -> r.get("event_type").equals("BILLING_RUN_COMPLETED")).findFirst().orElseThrow();
        assertEquals("ishtirak.billing-run-completed", run.get("topic"));
        assertEquals("admin", run.get("actor"));
        assertTrue(run.get("payload").toString().contains("\"created\":1"), run.get("payload").toString());

        Map<String, Object> payment = audit.stream().filter(r -> r.get("event_type").equals("PAYMENT_RECORDED")).findFirst().orElseThrow();
        assertEquals("ishtirak.payment-recorded", payment.get("topic"));
        assertEquals("collector", payment.get("actor"));
        assertTrue(payment.get("payload").toString().contains("\"amount\":100000"), payment.get("payload").toString());
        assertTrue(payment.get("payload").toString().contains("\"invoiceId\":" + invoice));
    }

    @Test
    void aVoidedInvoiceIsPublished() {
        int invoice = invoiceReadyToPay();
        assertEquals(200, post("/api/invoices/" + invoice + "/void", adminToken, "{\"reason\":\"Wrong reading\"}").status());

        List<Map<String, Object>> audit = awaitAudit(2);

        assertTrue(audit.stream().anyMatch(r -> r.get("event_type").equals("INVOICE_VOIDED")
                && r.get("payload").toString().contains("Wrong reading")), () -> "audit trail: " + audit);
    }

    @Test
    void aRefusedActionPublishesNothing() {
        int invoice = invoiceReadyToPay();
        // more than the balance: 409, the transaction rolls back, so no event may be published
        assertError(post("/api/invoices/" + invoice + "/payments", collectorToken,
                "{\"amount\":999999999,\"method\":\"CASH\"}"), 409, "OVERPAYMENT");
        assertEquals(201, post("/api/invoices/" + invoice + "/payments", collectorToken,
                "{\"amount\":5000,\"method\":\"TRANSFER\"}").status());

        List<Map<String, Object>> audit = awaitAudit(2);

        // the billing run and the one accepted payment; if the refused one had been published it would be here too
        assertEquals(2, audit.size(), () -> "audit trail: " + audit);
        assertEquals(1, audit.stream().filter(r -> r.get("event_type").equals("PAYMENT_RECORDED")).count());
        assertTrue(audit.stream().anyMatch(r -> r.get("payload").toString().contains("\"amount\":5000")));
    }

    @Test
    void theAuditTrailIsReadableByTheAdministratorOnly() {
        int invoice = invoiceReadyToPay();
        assertEquals(201, post("/api/invoices/" + invoice + "/payments", collectorToken,
                "{\"amount\":100000,\"method\":\"CASH\"}").status());
        awaitAudit(2);

        // newest first: the payment, then the billing run
        Response all = get("/api/audit", adminToken);
        assertEquals(200, all.status());
        assertEquals(2, all.body().get("totalElements").asInt());
        assertEquals("PAYMENT_RECORDED", all.body().get("content").get(0).get("type").asString());
        assertEquals("collector", all.body().get("content").get(0).get("actor").asString());
        assertEquals(100000, all.body().get("content").get(0).get("data").get("amount").asInt());
        assertEquals("BILLING_RUN_COMPLETED", all.body().get("content").get(1).get("type").asString());

        // filter and paging
        Response runs = get("/api/audit?type=BILLING_RUN_COMPLETED", adminToken);
        assertEquals(1, runs.body().get("content").size());
        assertEquals("2026-08", runs.body().get("content").get(0).get("data").get("month").asString());
        Response secondPage = get("/api/audit?page=1&size=1", adminToken);
        assertEquals(1, secondPage.body().get("content").size());
        assertEquals(2, secondPage.body().get("totalPages").asInt());

        assertError(get("/api/audit?type=NOT_A_TYPE", adminToken), 400, "VALIDATION_ERROR");
        assertError(get("/api/audit", collectorToken), 403, "FORBIDDEN");
        assertError(get("/api/audit", null), 401, "UNAUTHORIZED");
    }

    @Test
    void anEventDeliveredTwiceIsStoredOnce() {
        String message = "{\"eventId\":\"7b0c1f6e-3f0a-4d0e-9d52-6d1f0e0a1b2c\",\"type\":\"INVOICE_VOIDED\","
                + "\"occurredAt\":\"2026-08-31T10:15:00\",\"actorId\":" + userId("admin") + ",\"actor\":\"admin\","
                + "\"data\":{\"invoiceId\":1,\"reason\":\"test\"}}";

        assertTrue(auditService.record("ishtirak.invoice-voided", message));
        assertFalse(auditService.record("ishtirak.invoice-voided", message), "a redelivery is ignored");

        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM audit_event", Integer.class));
    }
}
