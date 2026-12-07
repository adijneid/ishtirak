package org.example.ishtirak.client.service;

import org.example.ishtirak.client.api.ApiClient;
import org.example.ishtirak.client.api.ApiException;
import org.example.ishtirak.client.api.GrpcClient;
import org.example.ishtirak.client.concurrent.Tasks;
import org.example.ishtirak.client.model.BillingPreview;
import org.example.ishtirak.client.util.Format;
import org.example.ishtirak.common.billing.BillingRunResponse;
import org.example.ishtirak.common.billing.MissingReading;
import org.example.ishtirak.common.reading.ReadingSheetRow;
import org.example.ishtirak.common.zone.ZoneResponse;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;

/** The monthly billing run (administrator only): its preview and the run itself, streamed over gRPC. */
public class BillingService {
    private final ApiClient rest;
    private final GrpcClient grpc;

    /**
     * Creates the service. Called once, by {@link Services}.
     *
     * @param rest REST client used for the reading sheets of the preview
     * @param grpc gRPC client used for the zones and for the streamed run
     */
    public BillingService(ApiClient rest, GrpcClient grpc) {
        this.rest = rest;
        this.grpc = grpc;
    }

    /**
     * Goes through the reading sheet of every zone to tell what a run of the month would do.
     *
     * @param month month to check
     * @return the meters without a reading and how many readings are ready or already invoiced
     * @throws ApiException if the server refuses a call or cannot be reached
     */
    public BillingPreview preview(YearMonth month) {
        List<MissingReading> missing = new ArrayList<>();
        int ready = 0;
        int invoiced = 0;
        for (ZoneResponse zone : grpc.getZones()) {
            for (ReadingSheetRow row : rest.getReadingSheet(month, zone.id())) {
                if (row.currentReading() == null) {
                    missing.add(new MissingReading(row.subscriptionId(), row.subscriber(), row.meterSerial(), zone.name()));
                } else if (row.invoiced()) {
                    invoiced++;
                } else {
                    ready++;
                }
            }
        }
        return new BillingPreview(missing, ready, invoiced);
    }

    /**
     * Generates the invoices of a month and reports the progress the server streams back.
     * Cancelling the task that runs this method cancels the gRPC call; the server then rolls back.
     *
     * @param month    month to bill
     * @param progress told about each subscription handled, e.g. "Billing 12 of 96: Georges Haddad"
     * @return the summary of the run
     * @throws ApiException          404 TARIFF_NOT_FOUND, 409 BILLING_IN_PROGRESS, or the server cannot be reached
     * @throws CancellationException if the run was cancelled before it finished
     */
    public BillingRunResponse run(YearMonth month, Tasks.Progress progress) {
        return grpc.runBilling(month, (processed, total, subscriber) ->
                progress.update(processed, total, "Billing " + processed + " of " + total + ": " + subscriber));
    }

    /**
     * Writes the result of a run as text. Makes no call to the server.
     *
     * @param run the summary of a finished run
     * @return the summary in one sentence, for the result line
     */
    public static String summary(BillingRunResponse run) {
        return run.created() + " invoices created for " + Format.month(run.month()) + ", total "
                + Format.lbp(run.totalBilled()) + ". " + run.skipped() + " already invoiced and skipped. "
                + run.missingReadings().size() + " meters without a reading.";
    }
}
