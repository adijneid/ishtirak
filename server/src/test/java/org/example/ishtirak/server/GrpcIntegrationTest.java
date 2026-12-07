package org.example.ishtirak.server;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Metadata;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.AbstractStub;
import io.grpc.stub.MetadataUtils;
import org.example.ishtirak.grpc.billing.BillingProgress;
import org.example.ishtirak.grpc.billing.BillingRunSummary;
import org.example.ishtirak.grpc.billing.BillingServiceGrpc;
import org.example.ishtirak.grpc.billing.RunBillingRequest;
import org.example.ishtirak.grpc.payment.ListPaymentsReply;
import org.example.ishtirak.grpc.payment.ListPaymentsRequest;
import org.example.ishtirak.grpc.payment.PaymentServiceGrpc;
import org.example.ishtirak.grpc.report.ArrearsReply;
import org.example.ishtirak.grpc.report.CashupReply;
import org.example.ishtirak.grpc.report.DashboardReply;
import org.example.ishtirak.grpc.report.GetArrearsRequest;
import org.example.ishtirak.grpc.report.GetCashupRequest;
import org.example.ishtirak.grpc.report.GetDashboardRequest;
import org.example.ishtirak.grpc.report.ReportServiceGrpc;
import org.example.ishtirak.grpc.tariff.ListTariffsReply;
import org.example.ishtirak.grpc.tariff.ListTariffsRequest;
import org.example.ishtirak.grpc.tariff.TariffServiceGrpc;
import org.example.ishtirak.grpc.user.ListUsersReply;
import org.example.ishtirak.grpc.user.ListUsersRequest;
import org.example.ishtirak.grpc.user.UserServiceGrpc;
import org.example.ishtirak.grpc.zone.ListZonesReply;
import org.example.ishtirak.grpc.zone.ListZonesRequest;
import org.example.ishtirak.grpc.zone.ZoneServiceGrpc;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.grpc.server.lifecycle.GrpcServerLifecycle;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Calls the real gRPC server (random port) with the generated stubs, exactly like the JavaFX client:
 * the token of the REST login travels in the "authorization" metadata. The data is created through
 * the REST API, so these tests also prove that REST and gRPC share one service layer.
 */
class GrpcIntegrationTest extends IntegrationTestBase {
    private static final Metadata.Key<String> AUTHORIZATION =
            Metadata.Key.of("authorization", Metadata.ASCII_STRING_MARSHALLER);
    private static final Metadata.Key<String> ERROR_CODE =
            Metadata.Key.of("error-code", Metadata.ASCII_STRING_MARSHALLER);

    @Autowired
    private GrpcServerLifecycle grpcServer;

    private ManagedChannel channel;

    @BeforeEach
    void openChannel() {
        channel = ManagedChannelBuilder.forAddress("localhost", grpcServer.getPort()).usePlaintext().build();
    }

    @AfterEach
    void closeChannel() throws InterruptedException {
        channel.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
    }

    /** Attaches the login token to every call of the stub, like the client does. */
    private <S extends AbstractStub<S>> S as(String token, S stub) {
        Metadata headers = new Metadata();
        if (token != null) {
            headers.put(AUTHORIZATION, "Bearer " + token);
        }
        return stub.withInterceptors(MetadataUtils.newAttachHeadersInterceptor(headers))
                .withDeadlineAfter(20, TimeUnit.SECONDS);
    }

    private void assertStatus(Status.Code status, String errorCode, Runnable call) {
        StatusRuntimeException error = assertThrows(StatusRuntimeException.class, call::run);
        assertEquals(status, error.getStatus().getCode(), () -> String.valueOf(error.getStatus()));
        assertEquals(errorCode, error.getTrailers().get(ERROR_CODE));
    }

    /** One zone, one subscriber with a 10A meter (initial reading 1000), tariff and reading 1100 for 2026-08. */
    private int billableSubscription() {
        int zone = createZone("Koura", false);
        int subscriber = createSubscriber("Georges Haddad", "03111222", zone);
        int subscription = createSubscription(subscriber, "MTR-1", 10, "1000.0", "2026-08-01");
        createTariff("2026-08", 44719);
        assertEquals(200, saveReading(adminToken, "2026-08", subscription, "1100.0").status());
        return subscriber;
    }

    // ---------- security: JWT in the call metadata, checked by the server interceptor ----------

    @Test
    void callWithoutTokenIsUnauthenticated() {
        assertStatus(Status.Code.UNAUTHENTICATED, "UNAUTHORIZED",
                () -> as(null, ZoneServiceGrpc.newBlockingStub(channel)).listZones(ListZonesRequest.getDefaultInstance()));
    }

    @Test
    void callWithBadTokenIsUnauthenticated() {
        assertStatus(Status.Code.UNAUTHENTICATED, "INVALID_TOKEN",
                () -> as("not-a-token", ZoneServiceGrpc.newBlockingStub(channel)).listZones(ListZonesRequest.getDefaultInstance()));
    }

    @Test
    void collectorCannotCallAdminRpcs() {
        assertStatus(Status.Code.PERMISSION_DENIED, "FORBIDDEN",
                () -> as(collectorToken, ReportServiceGrpc.newBlockingStub(channel))
                        .getDashboard(GetDashboardRequest.newBuilder().setMonth("2026-08").build()));
        assertStatus(Status.Code.PERMISSION_DENIED, "FORBIDDEN",
                () -> as(collectorToken, UserServiceGrpc.newBlockingStub(channel)).listUsers(ListUsersRequest.getDefaultInstance()));
        assertStatus(Status.Code.PERMISSION_DENIED, "FORBIDDEN",
                () -> as(collectorToken, TariffServiceGrpc.newBlockingStub(channel)).listTariffs(ListTariffsRequest.getDefaultInstance()));
        assertStatus(Status.Code.PERMISSION_DENIED, "FORBIDDEN",
                () -> as(collectorToken, BillingServiceGrpc.newBlockingStub(channel))
                        .runBilling(RunBillingRequest.newBuilder().setMonth("2026-08").build()).hasNext());
    }

    // ---------- unary RPCs ----------

    @Test
    void listZonesIsOpenToCollectorsAndMatchesRest() {
        createZone("Koura", false);
        createZone("Amioun", true);

        ListZonesReply reply = as(collectorToken, ZoneServiceGrpc.newBlockingStub(channel))
                .listZones(ListZonesRequest.getDefaultInstance());

        assertEquals(2, reply.getZonesCount());
        assertEquals("Amioun", reply.getZones(0).getName());
        assertTrue(reply.getZones(0).getIsRural());
        assertEquals(get("/api/zones", collectorToken).body().get(1).get("name").asString(), reply.getZones(1).getName());
    }

    @Test
    void listTariffsAndListUsers() {
        createTariff("2026-08", 44719);

        ListTariffsReply tariffs = as(adminToken, TariffServiceGrpc.newBlockingStub(channel))
                .listTariffs(ListTariffsRequest.getDefaultInstance());
        assertEquals(1, tariffs.getTariffsCount());
        assertEquals("2026-08", tariffs.getTariffs(0).getBillingMonth());
        assertEquals("44719", tariffs.getTariffs(0).getPricePerKwh());
        assertFalse(tariffs.getTariffs(0).getLocked());

        ListUsersReply users = as(adminToken, UserServiceGrpc.newBlockingStub(channel))
                .listUsers(ListUsersRequest.getDefaultInstance());
        assertEquals(3, users.getUsersCount());
        assertTrue(users.getUsersList().stream().anyMatch(u -> u.getUsername().equals("admin") && u.getRole().equals("ADMIN")));
    }

    @Test
    void reportsAndPaymentsMatchTheRestApi() {
        int subscriber = billableSubscription();
        assertEquals(200, runBilling("2026-08").status());
        int invoice = invoicesOf(subscriber).get(0).get("id").asInt();
        long due = invoicesOf(subscriber).get(0).get("amountDue").asLong();
        assertEquals(201, post("/api/invoices/" + invoice + "/payments", collectorToken,
                "{\"amount\":100000,\"method\":\"CASH\"}").status());

        ReportServiceGrpc.ReportServiceBlockingStub reports = as(adminToken, ReportServiceGrpc.newBlockingStub(channel));

        DashboardReply dashboard = reports.getDashboard(GetDashboardRequest.newBuilder().setMonth("2026-08").build());
        assertEquals(String.valueOf(due), dashboard.getBilled());
        assertEquals("100000", dashboard.getCollected());
        assertEquals(String.valueOf(due - 100000), dashboard.getOutstanding());
        assertEquals("Koura", dashboard.getZones(0).getZone());
        assertEquals(get("/api/reports/dashboard?month=2026-08", adminToken).body().get("collectionRate").asString(),
                dashboard.getCollectionRate());

        ArrearsReply arrears = reports.getArrears(GetArrearsRequest.getDefaultInstance());
        assertEquals(1, arrears.getRowsCount());
        assertEquals("Georges Haddad", arrears.getRows(0).getSubscriber());
        assertEquals(String.valueOf(due - 100000), arrears.getRows(0).getBalance());

        CashupReply cashup = reports.getCashup(GetCashupRequest.newBuilder().setDate(LocalDate.now().toString()).build());
        assertEquals("100000", cashup.getCash());
        assertEquals(1, cashup.getPayments());
        assertEquals("Field Collector", cashup.getCollectors(0).getCollector());

        ListPaymentsReply payments = as(collectorToken, PaymentServiceGrpc.newBlockingStub(channel))
                .listPayments(ListPaymentsRequest.newBuilder().setInvoiceId(invoice).build());
        assertEquals(1, payments.getPaymentsCount());
        assertEquals("100000", payments.getPayments(0).getAmount());
        assertEquals("CASH", payments.getPayments(0).getMethod());
        assertEquals("Field Collector", payments.getPayments(0).getReceivedBy());
    }

    @Test
    void errorsOfTheServiceLayerBecomeGrpcStatusCodes() {
        ReportServiceGrpc.ReportServiceBlockingStub reports = as(adminToken, ReportServiceGrpc.newBlockingStub(channel));
        assertStatus(Status.Code.INVALID_ARGUMENT, "VALIDATION_ERROR",
                () -> reports.getDashboard(GetDashboardRequest.newBuilder().setMonth("August").build()));
        assertStatus(Status.Code.NOT_FOUND, "NOT_FOUND",
                () -> reports.getArrears(GetArrearsRequest.newBuilder().setZoneId(999).build()));
        assertStatus(Status.Code.NOT_FOUND, "NOT_FOUND",
                () -> as(adminToken, PaymentServiceGrpc.newBlockingStub(channel))
                        .listPayments(ListPaymentsRequest.newBuilder().setInvoiceId(999).build()));
        assertStatus(Status.Code.NOT_FOUND, "TARIFF_NOT_FOUND",
                () -> as(adminToken, BillingServiceGrpc.newBlockingStub(channel))
                        .runBilling(RunBillingRequest.newBuilder().setMonth("2026-08").build()).hasNext());
    }

    // ---------- server-streaming RPC ----------

    @Test
    void runBillingStreamsProgressThenTheSummary() {
        int subscriber = billableSubscription();
        int second = createSubscriber("Maya Khoury", "03333444", createZone("Amioun", true));
        createSubscription(second, "MTR-2", 5, "0.0", "2026-08-01");   // no reading: reported as missing

        Iterator<BillingProgress> stream = as(adminToken, BillingServiceGrpc.newBlockingStub(channel))
                .runBilling(RunBillingRequest.newBuilder().setMonth("2026-08").build());
        List<BillingProgress> messages = new ArrayList<>();
        stream.forEachRemaining(messages::add);

        // one progress message per subscription, then the summary
        assertEquals(3, messages.size());
        assertEquals(1, messages.get(0).getProcessed());
        assertEquals(2, messages.get(0).getTotal());
        assertFalse(messages.get(0).hasSummary());
        assertEquals(2, messages.get(1).getProcessed());

        BillingProgress last = messages.get(2);
        assertTrue(last.hasSummary());
        BillingRunSummary summary = last.getSummary();
        assertEquals("2026-08", summary.getMonth());
        assertEquals(1, summary.getCreated());
        assertEquals(0, summary.getSkipped());
        assertEquals(1, summary.getMissingReadingsCount());
        assertEquals("MTR-2", summary.getMissingReadings(0).getMeterSerial());

        // the invoice really exists, and it is the one the REST API shows
        assertEquals(1, invoicesOf(subscriber).size());
        assertEquals(summary.getTotalBilled(), String.valueOf(invoicesOf(subscriber).get(0).get("amountDue").asLong()));

        // same service layer: a second run (over REST) is idempotent and skips the invoice made over gRPC
        assertEquals(1, runBilling("2026-08").body().get("skipped").asInt());
    }
}
