package org.example.ishtirak.server.billing;

import org.example.ishtirak.common.billing.BillingRunResponse;
import org.example.ishtirak.common.user.Role;
import org.example.ishtirak.server.IntegrationTestBase;
import org.example.ishtirak.server.security.SessionUser;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.YearMonth;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Race condition: two administrators start the billing run of the same month at the same time.
 * The first run is held in the middle (through its progress listener) while the second one arrives.
 */
class BillingConcurrencyIntegrationTest extends IntegrationTestBase {

    @Autowired
    private BillingService billingService;

    @Test
    void secondRunOfTheSameMonthIsRefusedWhileTheFirstIsInProgress() throws Exception {
        int zone = createZone("Koura", false);
        int subscriber = createSubscriber("Georges Haddad", "03111222", zone);
        int subscription = createSubscription(subscriber, "MTR-1", 10, "1000.0", "2026-08-01");
        createTariff("2026-08", 44719);
        assertEquals(200, saveReading(adminToken, "2026-08", subscription, "1100.0").status());

        CountDownLatch firstIsRunning = new CountDownLatch(1);
        CountDownLatch letFirstFinish = new CountDownLatch(1);
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            int adminId = userId("admin");
            Future<BillingRunResponse> first = pool.submit(() -> {
                // the service is called directly, so the test plays the part of the security filter
                SecurityContextHolder.getContext().setAuthentication(
                        new SessionUser(adminId, "admin", Role.ADMIN).toAuthentication());
                try {
                    return billingService.generateInvoices(YearMonth.of(2026, 8), (processed, total, name) -> {
                        firstIsRunning.countDown();
                        await(letFirstFinish);
                    });
                } finally {
                    SecurityContextHolder.clearContext();
                }
            });
            assertTrue(firstIsRunning.await(10, TimeUnit.SECONDS));

            // the same month is refused at once (no waiting), another month is not affected
            assertError(runBilling("2026-08"), 409, "BILLING_IN_PROGRESS");
            assertError(runBilling("2026-09"), 404, "TARIFF_NOT_FOUND");

            letFirstFinish.countDown();
            assertEquals(1, first.get(10, TimeUnit.SECONDS).created());
        } finally {
            letFirstFinish.countDown();
            pool.shutdownNow();
        }

        // once the first run is over the month can be run again; it is idempotent
        Response again = runBilling("2026-08");
        assertEquals(200, again.status());
        assertEquals(0, again.body().get("created").asInt());
        assertEquals(1, again.body().get("skipped").asInt());
        assertEquals(1, invoicesOf(subscriber).size());
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
