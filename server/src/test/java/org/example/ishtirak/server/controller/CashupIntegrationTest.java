package org.example.ishtirak.server.controller;

import org.example.ishtirak.server.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/** Daily cash-up report: what each collector received on a given day. */
class CashupIntegrationTest extends IntegrationTestBase {

    /** Two June invoices of 804,730 LBP each (5 A, 10 kWh, not rural); returns their ids. */
    private int[] twoInvoices() {
        int zone = createZone("Center", false);
        int a = createSubscriber("A", "03 100 001", zone);
        int b = createSubscriber("B", "03 100 002", zone);
        int ma = createSubscription(a, "CU-A", 5, "0", "2026-05-01");
        int mb = createSubscription(b, "CU-B", 5, "0", "2026-05-01");
        createTariff("2026-06", 41973);
        saveReading(collectorToken, "2026-06", ma, "10");
        saveReading(collectorToken, "2026-06", mb, "10");
        runBilling("2026-06");
        return new int[]{invoicesOf(a).get(0).get("id").asInt(), invoicesOf(b).get(0).get("id").asInt()};
    }

    private String pay(String token, int invoiceId, long amount, String method) {
        Response r = post("/api/invoices/" + invoiceId + "/payments", token,
                "{\"amount\":" + amount + ",\"method\":\"" + method + "\"}");
        assertEquals(201, r.status(), () -> r.body().toString());
        return r.body().get("receiptNo").asString();
    }

    private static void assertAmount(String expected, JsonNode value) {
        assertEquals(0, new BigDecimal(expected).compareTo(value.decimalValue()), () -> "got " + value);
    }

    @Test
    void totalsPerCollectorSplitIntoCashAndTransfer() {
        int[] invoices = twoInvoices();
        String first = pay(collectorToken, invoices[0], 300000, "CASH");
        pay(collectorToken, invoices[0], 200000, "TRANSFER");
        String last = pay(collectorToken, invoices[1], 100000, "CASH");
        pay(adminToken, invoices[1], 50000, "CASH");

        Response r = get("/api/reports/cashup?date=" + LocalDate.now(), adminToken);
        assertEquals(200, r.status(), () -> r.body().toString());
        JsonNode d = r.body();
        assertEquals(LocalDate.now().toString(), d.get("date").asString());
        assertAmount("450000", d.get("cash"));
        assertAmount("200000", d.get("transfer"));
        assertAmount("650000", d.get("total"));
        assertEquals(4, d.get("payments").asLong());

        JsonNode collectors = d.get("collectors");
        assertEquals(2, collectors.size());
        // ordered by name: "Field Collector" before "Operator Admin"
        JsonNode collector = collectors.get(0);
        assertEquals("Field Collector", collector.get("collector").asString());
        assertAmount("400000", collector.get("cash"));
        assertAmount("200000", collector.get("transfer"));
        assertAmount("600000", collector.get("total"));
        assertEquals(3, collector.get("payments").asLong());
        assertEquals(first, collector.get("firstReceipt").asString());
        assertEquals(last, collector.get("lastReceipt").asString());

        JsonNode admin = collectors.get(1);
        assertEquals("Operator Admin", admin.get("collector").asString());
        assertAmount("50000", admin.get("cash"));
        assertAmount("0", admin.get("transfer"));
        assertEquals(1, admin.get("payments").asLong());

        // the report agrees with the payment table
        assertEquals(0, new BigDecimal("650000").compareTo(jdbc.queryForObject(
                "SELECT SUM(amount) FROM payment WHERE paid_at::date = CURRENT_DATE", BigDecimal.class)));
    }

    @Test
    void onlyPaymentsOfTheRequestedDayCount() {
        int[] invoices = twoInvoices();
        pay(collectorToken, invoices[0], 300000, "CASH");
        pay(collectorToken, invoices[1], 100000, "CASH");
        // move the second payment to yesterday, 23:59
        jdbc.update("UPDATE payment SET paid_at = CURRENT_DATE - INTERVAL '1 minute' WHERE amount = 100000");

        JsonNode today = get("/api/reports/cashup?date=" + LocalDate.now(), adminToken).body();
        assertAmount("300000", today.get("total"));
        assertEquals(1, today.get("payments").asLong());

        JsonNode yesterday = get("/api/reports/cashup?date=" + LocalDate.now().minusDays(1), adminToken).body();
        assertAmount("100000", yesterday.get("total"));
        assertEquals(1, yesterday.get("payments").asLong());
    }

    @Test
    void aDayWithoutPaymentsGivesZeros() {
        JsonNode d = get("/api/reports/cashup?date=2026-01-15", adminToken).body();
        assertAmount("0", d.get("cash"));
        assertAmount("0", d.get("transfer"));
        assertAmount("0", d.get("total"));
        assertEquals(0, d.get("payments").asLong());
        assertEquals(0, d.get("collectors").size());
    }

    @Test
    void dateIsRequiredAndValidated() {
        assertError(get("/api/reports/cashup", adminToken), 400, "VALIDATION_ERROR");
        assertError(get("/api/reports/cashup?date=15/01/2026", adminToken), 400, "VALIDATION_ERROR");
    }

    @Test
    void cashupIsAdminOnly() {
        assertError(get("/api/reports/cashup?date=" + LocalDate.now(), collectorToken), 403, "FORBIDDEN");
    }
}
