package org.example.ishtirak.server.billing;

import io.grpc.stub.ServerCallStreamObserver;
import io.grpc.stub.StreamObserver;
import org.example.ishtirak.common.billing.BillingRunResponse;
import org.example.ishtirak.common.billing.MissingReading;
import org.example.ishtirak.grpc.billing.BillingProgress;
import org.example.ishtirak.grpc.billing.BillingRunSummary;
import org.example.ishtirak.grpc.billing.BillingServiceGrpc;
import org.example.ishtirak.grpc.billing.MissingReadingItem;
import org.example.ishtirak.grpc.billing.RunBillingRequest;
import org.example.ishtirak.server.exception.BadRequestException;
import org.springframework.grpc.server.service.GrpcService;
import org.springframework.security.access.prepost.PreAuthorize;

import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.concurrent.CancellationException;

/**
 * gRPC endpoint of the monthly billing run (billing.proto). It calls the same BillingService as
 * BillingController; the only difference is that the progress of the run is streamed to the caller.
 * Reserved for the administrator.
 */
@GrpcService
@PreAuthorize("hasRole('ADMIN')")
public class BillingGrpcService extends BillingServiceGrpc.BillingServiceImplBase {
    private final BillingService billingService;

    /**
     * Creates the gRPC service with the service it delegates to.
     *
     * @param billingService runs the monthly billing
     */
    public BillingGrpcService(BillingService billingService) {
        this.billingService = billingService;
    }

    /**
     * Server-streaming RunBilling: one BillingProgress per subscription while the run executes, then a
     * last message with the summary once the transaction has committed. If the client cancels the
     * call, the listener throws, BillingService rolls the transaction back and no invoice is created.
     * The exceptions below are turned into gRPC statuses by GrpcErrors.
     *
     * @param request          the month to bill, as text (yyyy-MM)
     * @param responseObserver stream that receives the progress messages and, last, the summary
     * @throws BadRequestException 400 VALIDATION_ERROR (INVALID_ARGUMENT) if the month is not a valid yyyy-MM
     * @throws org.example.ishtirak.server.exception.ResourceNotFoundException 404 TARIFF_NOT_FOUND
     *         (NOT_FOUND) if no tariff has been entered for the month
     * @throws org.example.ishtirak.server.exception.ConflictException 409 BILLING_IN_PROGRESS
     *         (FAILED_PRECONDITION) if the same month is being billed by another call right now
     */
    @Override
    public void runBilling(RunBillingRequest request, StreamObserver<BillingProgress> responseObserver) {
        YearMonth month = parseMonth(request.getMonth());
        ServerCallStreamObserver<BillingProgress> call = (ServerCallStreamObserver<BillingProgress>) responseObserver;

        BillingRunResponse run;
        try {
            run = billingService.generateInvoices(month, (processed, total, subscriber) -> {
                if (call.isCancelled()) {
                    throw new CancellationException("The billing run was cancelled by the caller");
                }
                call.onNext(BillingProgress.newBuilder()
                        .setProcessed(processed)
                        .setTotal(total)
                        .setSubscriber(subscriber)
                        .build());
            });
        } catch (CancellationException e) {
            return;   // rolled back; the caller is gone, there is nobody to answer
        }

        BillingRunSummary.Builder summary = BillingRunSummary.newBuilder()
                .setMonth(run.month().toString())
                .setCreated(run.created())
                .setSkipped(run.skipped())
                .setTotalBilled(run.totalBilled().toPlainString());
        for (MissingReading missing : run.missingReadings()) {
            summary.addMissingReadings(MissingReadingItem.newBuilder()
                    .setSubscriptionId(missing.subscriptionId())
                    .setSubscriber(missing.subscriber())
                    .setMeterSerial(missing.meterSerial())
                    .setZone(missing.zone()));
        }
        int handled = run.created() + run.skipped() + run.missingReadings().size();
        call.onNext(BillingProgress.newBuilder()
                .setProcessed(handled)
                .setTotal(handled)
                .setSummary(summary)
                .build());
        call.onCompleted();
    }

    /**
     * Parses the month of the request.
     *
     * @param month the month as text, e.g. 2026-08
     * @return the parsed month
     * @throws BadRequestException 400 VALIDATION_ERROR if the text is not a valid yyyy-MM month
     */
    private static YearMonth parseMonth(String month) {
        try {
            return YearMonth.parse(month);
        } catch (DateTimeParseException e) {
            throw new BadRequestException("month", "must be a month like 2026-08");
        }
    }
}
