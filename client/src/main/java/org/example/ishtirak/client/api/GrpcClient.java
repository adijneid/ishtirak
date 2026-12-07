package org.example.ishtirak.client.api;

import io.grpc.CallOptions;
import io.grpc.Channel;
import io.grpc.ClientCall;
import io.grpc.ClientInterceptor;
import io.grpc.ForwardingClientCall;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Metadata;
import io.grpc.MethodDescriptor;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import org.example.ishtirak.client.session.SessionContext;
import org.example.ishtirak.common.billing.BillingRunResponse;
import org.example.ishtirak.common.billing.MissingReading;
import org.example.ishtirak.common.dto.ErrorResponse;
import org.example.ishtirak.common.dto.FieldErrorResponse;
import org.example.ishtirak.common.payment.PaymentHistoryItem;
import org.example.ishtirak.common.payment.PaymentMethod;
import org.example.ishtirak.common.report.ArrearsRow;
import org.example.ishtirak.common.report.CashupResponse;
import org.example.ishtirak.common.report.CashupRow;
import org.example.ishtirak.common.report.DashboardResponse;
import org.example.ishtirak.common.report.ZoneCollection;
import org.example.ishtirak.common.tariff.TariffResponse;
import org.example.ishtirak.common.user.Role;
import org.example.ishtirak.common.user.UserResponse;
import org.example.ishtirak.common.zone.ZoneResponse;
import org.example.ishtirak.grpc.billing.BillingProgress;
import org.example.ishtirak.grpc.billing.BillingRunSummary;
import org.example.ishtirak.grpc.billing.BillingServiceGrpc;
import org.example.ishtirak.grpc.billing.RunBillingRequest;
import org.example.ishtirak.grpc.payment.ListPaymentsRequest;
import org.example.ishtirak.grpc.payment.PaymentServiceGrpc;
import org.example.ishtirak.grpc.report.CashupReply;
import org.example.ishtirak.grpc.report.DashboardReply;
import org.example.ishtirak.grpc.report.GetArrearsRequest;
import org.example.ishtirak.grpc.report.GetCashupRequest;
import org.example.ishtirak.grpc.report.GetDashboardRequest;
import org.example.ishtirak.grpc.report.ReportServiceGrpc;
import org.example.ishtirak.grpc.tariff.ListTariffsRequest;
import org.example.ishtirak.grpc.tariff.TariffServiceGrpc;
import org.example.ishtirak.grpc.user.ListUsersRequest;
import org.example.ishtirak.grpc.user.UserServiceGrpc;
import org.example.ishtirak.grpc.zone.ListZonesRequest;
import org.example.ishtirak.grpc.zone.ZoneServiceGrpc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * The gRPC half of the client layer (ApiClient is the REST half): the only class that opens a gRPC
 * channel and uses the generated stubs. It sends the login token in the call metadata, gives every
 * call a deadline, converts the protobuf messages to the DTOs of the common module, and reports
 * failures as the same ApiException as a REST call, so the controllers handle both the same way.
 * Calls are blocking, so they run in a background Task (see Tasks.run).
 */
public class GrpcClient {
    private static final GrpcClient INSTANCE = new GrpcClient(
            System.getProperty("ishtirak.grpc.host", "localhost"),
            Integer.getInteger("ishtirak.grpc.port", 9090));

    private static final Metadata.Key<String> AUTHORIZATION =
            Metadata.Key.of("authorization", Metadata.ASCII_STRING_MARSHALLER);
    private static final Metadata.Key<String> ERROR_CODE =
            Metadata.Key.of("error-code", Metadata.ASCII_STRING_MARSHALLER);
    private static final Metadata.Key<String> FIELD_ERROR =
            Metadata.Key.of("field-error", Metadata.ASCII_STRING_MARSHALLER);

    /** Unary calls must answer within this time; then the call fails like a lost connection. */
    private static final long UNARY_TIMEOUT_SECONDS = 30;
    /** The billing run streams for as long as it works, so it gets a much longer deadline. */
    private static final long STREAM_TIMEOUT_MINUTES = 10;

    private final ManagedChannel channel;

    /**
     * Prepares the channel; the connection itself is only opened by the first call.
     *
     * @param host name or address of the server
     * @param port gRPC port of the server
     */
    public GrpcClient(String host, int port) {
        this.channel = ManagedChannelBuilder.forAddress(host, port)
                .usePlaintext()
                .intercept(new TokenInterceptor())
                .build();
    }

    /**
     * @return the instance shared by the whole application
     */
    public static GrpcClient get() {
        return INSTANCE;
    }

    /** Closes the channel and its threads; called once when the application exits. */
    public void shutdown() {
        channel.shutdownNow();
    }

    /** Receives the progress of the billing run; called on the background thread of the call. */
    @FunctionalInterface
    public interface BillingProgressHandler {
        /**
         * Called once for every subscription the server has handled.
         *
         * @param processed  subscriptions handled so far
         * @param total      subscriptions active in the month
         * @param subscriber subscriber handled last
         */
        void onProgress(int processed, int total, String subscriber);
    }

    // ---------------- billing (server streaming) ----------------

    /**
     * Runs the billing of a month and follows its progress message by message. Interrupting the
     * calling thread (Task.cancel) cancels the call, and the server then rolls the run back.
     *
     * @param month      month to bill
     * @param onProgress told about every subscription the server handles
     * @return the summary of the run, sent by the server in the last message
     * @throws ApiException          if the server refuses the run (e.g. 404 TARIFF_NOT_FOUND) or cannot be reached
     * @throws CancellationException if the call was cancelled before the summary arrived
     * @throws IllegalStateException if the stream ended without a summary
     */
    public BillingRunResponse runBilling(YearMonth month, BillingProgressHandler onProgress) {
        return call(() -> {
            Iterator<BillingProgress> stream = BillingServiceGrpc.newBlockingStub(channel)
                    .withDeadlineAfter(STREAM_TIMEOUT_MINUTES, TimeUnit.MINUTES)
                    .runBilling(RunBillingRequest.newBuilder().setMonth(month.toString()).build());
            BillingRunSummary summary = null;
            while (stream.hasNext()) {
                BillingProgress progress = stream.next();
                if (progress.hasSummary()) {
                    summary = progress.getSummary();
                } else {
                    onProgress.onProgress(progress.getProcessed(), progress.getTotal(), progress.getSubscriber());
                }
            }
            if (summary == null) {
                throw new IllegalStateException("The billing run ended without a summary");
            }
            List<MissingReading> missing = summary.getMissingReadingsList().stream()
                    .map(m -> new MissingReading(m.getSubscriptionId(), m.getSubscriber(), m.getMeterSerial(), m.getZone()))
                    .toList();
            return new BillingRunResponse(YearMonth.parse(summary.getMonth()), summary.getCreated(),
                    summary.getSkipped(), missing, new BigDecimal(summary.getTotalBilled()));
        });
    }

    // ---------------- reports (unary) ----------------

    /**
     * @param month month of the dashboard
     * @return billed, collected and outstanding amounts of the month, in total and per zone
     * @throws ApiException if the server refuses the call or cannot be reached
     */
    public DashboardResponse getDashboard(YearMonth month) {
        return call(() -> {
            DashboardReply reply = ReportServiceGrpc.newBlockingStub(channel)
                    .withDeadlineAfter(UNARY_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .getDashboard(GetDashboardRequest.newBuilder().setMonth(month.toString()).build());
            List<ZoneCollection> zones = reply.getZonesList().stream()
                    .map(z -> new ZoneCollection(z.getZoneId(), z.getZone(),
                            new BigDecimal(z.getBilled()), new BigDecimal(z.getCollected())))
                    .toList();
            return new DashboardResponse(YearMonth.parse(reply.getMonth()), new BigDecimal(reply.getBilled()),
                    new BigDecimal(reply.getCollected()), new BigDecimal(reply.getOutstanding()),
                    new BigDecimal(reply.getCollectionRate()), reply.getMissingReadings(), zones);
        });
    }

    /**
     * @param zoneId zone to report on, or null for all zones
     * @return the subscribers who still owe money, largest balance first
     * @throws ApiException if the server refuses the call (e.g. 404 unknown zone) or cannot be reached
     */
    public List<ArrearsRow> getArrears(Integer zoneId) {
        return call(() -> {
            GetArrearsRequest.Builder request = GetArrearsRequest.newBuilder();
            if (zoneId != null) {
                request.setZoneId(zoneId);
            }
            return ReportServiceGrpc.newBlockingStub(channel)
                    .withDeadlineAfter(UNARY_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .getArrears(request.build())
                    .getRowsList().stream()
                    .map(r -> new ArrearsRow(r.getSubscriberId(), r.getSubscriber(), r.getPhone(), r.getZone(),
                            r.getUnpaidInvoices(), new BigDecimal(r.getBalance())))
                    .toList();
        });
    }

    /**
     * @param date day of the cash-up
     * @return the cash and transfer totals each collector received on that day
     * @throws ApiException if the server refuses the call or cannot be reached
     */
    public CashupResponse getCashup(LocalDate date) {
        return call(() -> {
            CashupReply reply = ReportServiceGrpc.newBlockingStub(channel)
                    .withDeadlineAfter(UNARY_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .getCashup(GetCashupRequest.newBuilder().setDate(date.toString()).build());
            List<CashupRow> collectors = reply.getCollectorsList().stream()
                    .map(c -> new CashupRow(c.getUserId(), c.getCollector(), new BigDecimal(c.getCash()),
                            new BigDecimal(c.getTransfer()), new BigDecimal(c.getTotal()), c.getPayments(),
                            c.getFirstReceipt(), c.getLastReceipt()))
                    .toList();
            return new CashupResponse(LocalDate.parse(reply.getDate()), new BigDecimal(reply.getCash()),
                    new BigDecimal(reply.getTransfer()), new BigDecimal(reply.getTotal()), reply.getPayments(), collectors);
        });
    }

    // ---------------- lists (unary) ----------------

    /**
     * @return all zones ordered by name, with their subscriber counts
     * @throws ApiException if the server refuses the call or cannot be reached
     */
    public List<ZoneResponse> getZones() {
        return call(() -> ZoneServiceGrpc.newBlockingStub(channel)
                .withDeadlineAfter(UNARY_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .listZones(ListZonesRequest.getDefaultInstance())
                .getZonesList().stream()
                .map(z -> new ZoneResponse(z.getId(), z.getName(), z.getIsRural(), z.getSubscriberCount()))
                .toList());
    }

    /**
     * @return all monthly tariffs, newest first
     * @throws ApiException if the server refuses the call or cannot be reached
     */
    public List<TariffResponse> getTariffs() {
        return call(() -> TariffServiceGrpc.newBlockingStub(channel)
                .withDeadlineAfter(UNARY_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .listTariffs(ListTariffsRequest.getDefaultInstance())
                .getTariffsList().stream()
                .map(t -> new TariffResponse(t.getId(), YearMonth.parse(t.getBillingMonth()),
                        new BigDecimal(t.getPricePerKwh()), new BigDecimal(t.getFee5A()), new BigDecimal(t.getFee10A()),
                        new BigDecimal(t.getFeePerExtra5A()), new BigDecimal(t.getRuralUpliftPct()), t.getLocked()))
                .toList());
    }

    /**
     * @param invoiceId invoice whose payments are wanted
     * @return the payments recorded on the invoice, oldest first
     * @throws ApiException if the server refuses the call (e.g. 404 unknown invoice) or cannot be reached
     */
    public List<PaymentHistoryItem> getPayments(int invoiceId) {
        return call(() -> PaymentServiceGrpc.newBlockingStub(channel)
                .withDeadlineAfter(UNARY_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .listPayments(ListPaymentsRequest.newBuilder().setInvoiceId(invoiceId).build())
                .getPaymentsList().stream()
                .map(p -> new PaymentHistoryItem(p.getPaymentId(), p.getInvoiceId(), p.getReceiptNo(),
                        new BigDecimal(p.getAmount()), PaymentMethod.valueOf(p.getMethod()),
                        LocalDateTime.parse(p.getPaidAt()), p.getReceivedBy()))
                .toList());
    }

    /**
     * @return all user accounts
     * @throws ApiException if the server refuses the call or cannot be reached
     */
    public List<UserResponse> getUsers() {
        return call(() -> UserServiceGrpc.newBlockingStub(channel)
                .withDeadlineAfter(UNARY_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .listUsers(ListUsersRequest.getDefaultInstance())
                .getUsersList().stream()
                .map(u -> new UserResponse(u.getId(), u.getUsername(), u.getFullName(), Role.valueOf(u.getRole()), u.getActive()))
                .toList());
    }

    // ---------------- plumbing ----------------

    /**
     * Runs a stub call and turns a gRPC failure into the client's ApiException.
     *
     * @param stubCall the call to run, with the conversion of its reply
     * @param <T>      type of the result
     * @return what the call returned
     * @throws ApiException          if the server refuses the call, cannot be reached or does not answer before
     *                               the deadline
     * @throws CancellationException if the call was cancelled
     */
    private static <T> T call(Supplier<T> stubCall) {
        try {
            return stubCall.get();
        } catch (StatusRuntimeException e) {
            throw translate(e);
        }
    }

    /**
     * Maps a gRPC status to what the same failure looks like over REST: the HTTP status, the error
     * code of the "error-code" trailer and the field errors of the "field-error" trailers.
     * An unreachable server and an expired deadline both count as a lost connection.
     * The exception is returned, not thrown, so the caller writes "throw translate(e)".
     *
     * @param e the failure raised by a gRPC stub
     * @return a CancellationException for a cancelled call, otherwise an ApiException
     */
    static RuntimeException translate(StatusRuntimeException e) {
        Status.Code code = e.getStatus().getCode();
        if (code == Status.Code.CANCELLED) {
            return new CancellationException("The call was cancelled");
        }
        if (code == Status.Code.UNAVAILABLE || code == Status.Code.DEADLINE_EXCEEDED) {
            return ApiException.connectionLost(e);
        }
        int http = switch (code) {
            case INVALID_ARGUMENT -> 400;
            case UNAUTHENTICATED -> 401;
            case PERMISSION_DENIED -> 403;
            case NOT_FOUND -> 404;
            case FAILED_PRECONDITION, ABORTED, ALREADY_EXISTS -> 409;
            default -> 500;
        };
        Metadata trailers = e.getTrailers();
        String errorCode = trailers == null ? null : trailers.get(ERROR_CODE);
        List<FieldErrorResponse> fields = new ArrayList<>();
        Iterable<String> fieldErrors = trailers == null ? null : trailers.getAll(FIELD_ERROR);
        if (fieldErrors != null) {
            for (String entry : fieldErrors) {
                int equals = entry.indexOf('=');
                fields.add(equals < 0 ? new FieldErrorResponse("", entry)
                        : new FieldErrorResponse(entry.substring(0, equals), entry.substring(equals + 1)));
            }
        }
        String message = e.getStatus().getDescription() == null ? code.name() : e.getStatus().getDescription();
        return new ApiException(new ErrorResponse(http, errorCode == null ? "GRPC_" + code.name() : errorCode,
                message, fields, LocalDateTime.now()));
    }

    /** Adds "authorization: Bearer token" to the metadata of every call made after login. */
    private static final class TokenInterceptor implements ClientInterceptor {
        /**
         * Wraps every outgoing call so that the token of the session is added when the call starts.
         *
         * @param method  the remote method that is called
         * @param options options of the call, e.g. its deadline
         * @param next    the channel the call continues on
         * @param <ReqT>  type of the request message
         * @param <RespT> type of the reply message
         * @return the call, with the "authorization" header added at start when a user is logged in
         */
        @Override
        public <ReqT, RespT> ClientCall<ReqT, RespT> interceptCall(MethodDescriptor<ReqT, RespT> method,
                                                                   CallOptions options, Channel next) {
            return new ForwardingClientCall.SimpleForwardingClientCall<>(next.newCall(method, options)) {
                /**
                 * Adds the token to the headers, then starts the call.
                 *
                 * @param listener receives the replies of the call
                 * @param headers  metadata sent with the call; "authorization" is added to it
                 */
                @Override
                public void start(Listener<RespT> listener, Metadata headers) {
                    String token = SessionContext.getToken();
                    if (token != null) {
                        headers.put(AUTHORIZATION, "Bearer " + token);
                    }
                    super.start(listener, headers);
                }
            };
        }
    }
}
