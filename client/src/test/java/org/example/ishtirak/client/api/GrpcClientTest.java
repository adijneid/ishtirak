package org.example.ishtirak.client.api;

import io.grpc.Metadata;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import io.grpc.ServerInterceptor;
import io.grpc.Status;
import io.grpc.stub.ServerCallStreamObserver;
import io.grpc.stub.StreamObserver;
import org.example.ishtirak.client.session.SessionContext;
import org.example.ishtirak.common.auth.LoginResponse;
import org.example.ishtirak.common.billing.BillingRunResponse;
import org.example.ishtirak.common.report.DashboardResponse;
import org.example.ishtirak.common.zone.ZoneResponse;
import org.example.ishtirak.grpc.billing.BillingProgress;
import org.example.ishtirak.grpc.billing.BillingRunSummary;
import org.example.ishtirak.grpc.billing.BillingServiceGrpc;
import org.example.ishtirak.grpc.billing.MissingReadingItem;
import org.example.ishtirak.grpc.billing.RunBillingRequest;
import org.example.ishtirak.grpc.report.ArrearsReply;
import org.example.ishtirak.grpc.report.DashboardReply;
import org.example.ishtirak.grpc.report.GetArrearsRequest;
import org.example.ishtirak.grpc.report.GetDashboardRequest;
import org.example.ishtirak.grpc.report.ReportServiceGrpc;
import org.example.ishtirak.grpc.report.ZoneCollectionItem;
import org.example.ishtirak.grpc.zone.ListZonesReply;
import org.example.ishtirak.grpc.zone.ListZonesRequest;
import org.example.ishtirak.grpc.zone.ZoneItem;
import org.example.ishtirak.grpc.zone.ZoneServiceGrpc;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * GrpcClient against a small real gRPC server with scripted services: checks the token metadata, the
 * conversion of protobuf messages to DTOs, the streaming call and the translation of status codes.
 */
class GrpcClientTest {
    private static final Metadata.Key<String> AUTHORIZATION =
            Metadata.Key.of("authorization", Metadata.ASCII_STRING_MARSHALLER);
    private static final Metadata.Key<String> ERROR_CODE =
            Metadata.Key.of("error-code", Metadata.ASCII_STRING_MARSHALLER);
    private static final Metadata.Key<String> FIELD_ERROR =
            Metadata.Key.of("field-error", Metadata.ASCII_STRING_MARSHALLER);

    private final AtomicReference<String> seenAuthorization = new AtomicReference<>();
    private final CountDownLatch serverSawCancel = new CountDownLatch(1);
    private Server server;
    private GrpcClient client;

    @BeforeEach
    void startServer() throws Exception {
        server = ServerBuilder.forPort(0)
                .intercept(new ServerInterceptor() {
                    @Override
                    public <ReqT, RespT> ServerCall.Listener<ReqT> interceptCall(ServerCall<ReqT, RespT> call,
                            Metadata headers, ServerCallHandler<ReqT, RespT> next) {
                        seenAuthorization.set(headers.get(AUTHORIZATION));
                        return next.startCall(call, headers);
                    }
                })
                .addService(new ZoneServiceGrpc.ZoneServiceImplBase() {
                    @Override
                    public void listZones(ListZonesRequest request, StreamObserver<ListZonesReply> observer) {
                        observer.onNext(ListZonesReply.newBuilder()
                                .addZones(ZoneItem.newBuilder().setId(7).setName("Koura").setIsRural(true).setSubscriberCount(12))
                                .build());
                        observer.onCompleted();
                    }
                })
                .addService(new ReportServiceGrpc.ReportServiceImplBase() {
                    @Override
                    public void getDashboard(GetDashboardRequest request, StreamObserver<DashboardReply> observer) {
                        if (request.getMonth().equals("2020-01")) {
                            Metadata trailers = new Metadata();
                            trailers.put(ERROR_CODE, "VALIDATION_ERROR");
                            trailers.put(FIELD_ERROR, "month=must be a month like 2026-08");
                            observer.onError(Status.INVALID_ARGUMENT.withDescription("Validation failed").asRuntimeException(trailers));
                            return;
                        }
                        observer.onNext(DashboardReply.newBuilder()
                                .setMonth(request.getMonth()).setBilled("5156900").setCollected("100000")
                                .setOutstanding("5056900").setCollectionRate("1.9").setMissingReadings(3)
                                .addZones(ZoneCollectionItem.newBuilder().setZoneId(7).setZone("Koura")
                                        .setBilled("5156900").setCollected("100000"))
                                .build());
                        observer.onCompleted();
                    }

                    @Override
                    public void getArrears(GetArrearsRequest request, StreamObserver<ArrearsReply> observer) {
                        Metadata trailers = new Metadata();
                        trailers.put(ERROR_CODE, request.getZoneId() == 401 ? "TOKEN_EXPIRED" : "NOT_FOUND");
                        observer.onError((request.getZoneId() == 401 ? Status.UNAUTHENTICATED : Status.NOT_FOUND)
                                .withDescription("Zone not found: " + request.getZoneId()).asRuntimeException(trailers));
                    }
                })
                .addService(new BillingServiceGrpc.BillingServiceImplBase() {
                    @Override
                    public void runBilling(RunBillingRequest request, StreamObserver<BillingProgress> observer) {
                        observer.onNext(BillingProgress.newBuilder().setProcessed(1).setTotal(2).setSubscriber("Georges").build());
                        if (request.getMonth().equals("2026-09")) {
                            // never finishes: the test cancels it
                            ((ServerCallStreamObserver<BillingProgress>) observer).setOnCancelHandler(serverSawCancel::countDown);
                            return;
                        }
                        observer.onNext(BillingProgress.newBuilder().setProcessed(2).setTotal(2).setSubscriber("Maya").build());
                        observer.onNext(BillingProgress.newBuilder().setProcessed(2).setTotal(2)
                                .setSummary(BillingRunSummary.newBuilder().setMonth("2026-08").setCreated(1).setSkipped(0)
                                        .setTotalBilled("5156900")
                                        .addMissingReadings(MissingReadingItem.newBuilder().setSubscriptionId(4)
                                                .setSubscriber("Maya").setMeterSerial("MTR-2").setZone("Amioun")))
                                .build());
                        observer.onCompleted();
                    }
                })
                .build()
                .start();
        client = new GrpcClient("localhost", server.getPort());
        SessionContext.start(new LoginResponse("token-123", "ADMIN", "Operator Admin", 1, "admin"));
    }

    @AfterEach
    void stopServer() {
        SessionContext.clear();
        client.shutdown();
        server.shutdownNow();
    }

    @Test
    void sendsTheLoginTokenInTheCallMetadataAndConvertsTheReply() {
        List<ZoneResponse> zones = client.getZones();

        assertEquals("Bearer token-123", seenAuthorization.get());
        assertEquals(List.of(new ZoneResponse(7, "Koura", true, 12)), zones);
    }

    @Test
    void decimalsSurviveTheTripAsStrings() {
        DashboardResponse dashboard = client.getDashboard(YearMonth.of(2026, 8));

        assertEquals(YearMonth.of(2026, 8), dashboard.month());
        assertEquals(new BigDecimal("5156900"), dashboard.billed());
        assertEquals(new BigDecimal("1.9"), dashboard.collectionRate());
        assertEquals(3, dashboard.missingReadings());
        assertEquals("Koura", dashboard.zones().get(0).zone());
    }

    @Test
    void streamingCallReportsEveryProgressMessageThenReturnsTheSummary() {
        List<String> progress = new ArrayList<>();

        BillingRunResponse run = client.runBilling(YearMonth.of(2026, 8),
                (processed, total, subscriber) -> progress.add(processed + "/" + total + " " + subscriber));

        assertEquals(List.of("1/2 Georges", "2/2 Maya"), progress);
        assertEquals(1, run.created());
        assertEquals(new BigDecimal("5156900"), run.totalBilled());
        assertEquals("MTR-2", run.missingReadings().get(0).meterSerial());
    }

    @Test
    void interruptingTheThreadCancelsTheStreamOnTheServer() throws Exception {
        AtomicReference<Throwable> failure = new AtomicReference<>();
        CountDownLatch firstMessage = new CountDownLatch(1);
        Thread caller = new Thread(() -> {
            try {
                client.runBilling(YearMonth.of(2026, 9), (processed, total, subscriber) -> firstMessage.countDown());
            } catch (Throwable t) {
                failure.set(t);
            }
        });
        caller.start();
        assertTrue(firstMessage.await(10, TimeUnit.SECONDS));

        caller.interrupt();   // what Task.cancel() does
        caller.join(10_000);

        assertInstanceOf(CancellationException.class, failure.get());
        assertTrue(serverSawCancel.await(10, TimeUnit.SECONDS), "the server must be told to stop");
    }

    @Test
    void statusCodesBecomeTheSameApiExceptionAsRestErrors() {
        ApiException notFound = assertThrows(ApiException.class, () -> client.getArrears(999));
        assertEquals(404, notFound.getStatus());
        assertEquals("NOT_FOUND", notFound.getCode());
        assertEquals("Zone not found: 999", notFound.getMessage());

        ApiException expired = assertThrows(ApiException.class, () -> client.getArrears(401));
        assertEquals(401, expired.getStatus());
        assertEquals("TOKEN_EXPIRED", expired.getCode());

        ApiException invalid = assertThrows(ApiException.class, () -> client.getDashboard(YearMonth.of(2020, 1)));
        assertEquals(400, invalid.getStatus());
        assertEquals("month", invalid.getFieldErrors().get(0).field());
        assertEquals("must be a month like 2026-08", invalid.getFieldErrors().get(0).message());
    }

    @Test
    void anUnreachableServerIsALostConnectionNotAStackTrace() {
        server.shutdownNow();

        ApiException error = assertThrows(ApiException.class, () -> client.getZones());

        assertTrue(error.isConnectionLost());
    }
}
