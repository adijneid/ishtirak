package org.example.ishtirak.server.report;

import io.grpc.stub.StreamObserver;
import org.example.ishtirak.common.report.ArrearsRow;
import org.example.ishtirak.common.report.CashupResponse;
import org.example.ishtirak.common.report.CashupRow;
import org.example.ishtirak.common.report.DashboardResponse;
import org.example.ishtirak.common.report.ZoneCollection;
import org.example.ishtirak.grpc.report.ArrearsItem;
import org.example.ishtirak.grpc.report.ArrearsReply;
import org.example.ishtirak.grpc.report.CashupItem;
import org.example.ishtirak.grpc.report.CashupReply;
import org.example.ishtirak.grpc.report.DashboardReply;
import org.example.ishtirak.grpc.report.GetArrearsRequest;
import org.example.ishtirak.grpc.report.GetCashupRequest;
import org.example.ishtirak.grpc.report.GetDashboardRequest;
import org.example.ishtirak.grpc.report.ReportServiceGrpc;
import org.example.ishtirak.grpc.report.ZoneCollectionItem;
import org.example.ishtirak.server.exception.BadRequestException;
import org.springframework.grpc.server.service.GrpcService;
import org.springframework.security.access.prepost.PreAuthorize;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;

/**
 * gRPC endpoint of the admin reports (report.proto). Like ReportController it only translates the
 * request and the answer; the numbers come from the same ReportService, so nothing is duplicated.
 * Every RPC is reserved for the administrator.
 */
@GrpcService
@PreAuthorize("hasRole('ADMIN')")
public class ReportGrpcService extends ReportServiceGrpc.ReportServiceImplBase {
    private final ReportService reportService;

    /**
     * Creates the gRPC service.
     *
     * @param reportService computes the reports
     */
    public ReportGrpcService(ReportService reportService) {
        this.reportService = reportService;
    }

    /**
     * Unary GetDashboard: the month's billed, collected and outstanding amounts, in total and per zone.
     *
     * @param request          carries the month as yyyy-MM text
     * @param responseObserver receives the single reply, then the completion signal
     * @throws BadRequestException 400 VALIDATION_ERROR (gRPC INVALID_ARGUMENT) if the month is not yyyy-MM
     */
    @Override
    public void getDashboard(GetDashboardRequest request, StreamObserver<DashboardReply> responseObserver) {
        DashboardResponse dashboard = reportService.dashboard(parseMonth(request.getMonth()));

        DashboardReply.Builder reply = DashboardReply.newBuilder()
                .setMonth(dashboard.month().toString())
                .setBilled(dashboard.billed().toPlainString())
                .setCollected(dashboard.collected().toPlainString())
                .setOutstanding(dashboard.outstanding().toPlainString())
                .setCollectionRate(dashboard.collectionRate().toPlainString())
                .setMissingReadings(dashboard.missingReadings());
        for (ZoneCollection zone : dashboard.zones()) {
            reply.addZones(ZoneCollectionItem.newBuilder()
                    .setZoneId(zone.zoneId())
                    .setZone(zone.zone())
                    .setBilled(zone.billed().toPlainString())
                    .setCollected(zone.collected().toPlainString()));
        }
        responseObserver.onNext(reply.build());
        responseObserver.onCompleted();
    }

    /**
     * Unary GetArrears: subscribers who still owe money, largest balance first.
     *
     * @param request          carries the optional zone id; all zones when it is not set
     * @param responseObserver receives the single reply, then the completion signal
     * @throws org.example.ishtirak.server.exception.ResourceNotFoundException 404 NOT_FOUND (gRPC NOT_FOUND)
     *         if a zone id is given and no zone has this id
     */
    @Override
    public void getArrears(GetArrearsRequest request, StreamObserver<ArrearsReply> responseObserver) {
        ArrearsReply.Builder reply = ArrearsReply.newBuilder();
        for (ArrearsRow row : reportService.arrears(request.hasZoneId() ? request.getZoneId() : null)) {
            reply.addRows(ArrearsItem.newBuilder()
                    .setSubscriberId(row.subscriberId())
                    .setSubscriber(row.subscriber())
                    .setPhone(row.phone())
                    .setZone(row.zone())
                    .setUnpaidInvoices(row.unpaidInvoices())
                    .setBalance(row.balance().toPlainString()));
        }
        responseObserver.onNext(reply.build());
        responseObserver.onCompleted();
    }

    /**
     * Unary GetCashup: the cash and transfer totals each collector received on one day.
     *
     * @param request          carries the day as yyyy-MM-dd text
     * @param responseObserver receives the single reply, then the completion signal
     * @throws BadRequestException 400 VALIDATION_ERROR (gRPC INVALID_ARGUMENT) if the date is not yyyy-MM-dd
     */
    @Override
    public void getCashup(GetCashupRequest request, StreamObserver<CashupReply> responseObserver) {
        CashupResponse cashup = reportService.cashup(parseDate(request.getDate()));

        CashupReply.Builder reply = CashupReply.newBuilder()
                .setDate(cashup.date().toString())
                .setCash(cashup.cash().toPlainString())
                .setTransfer(cashup.transfer().toPlainString())
                .setTotal(cashup.total().toPlainString())
                .setPayments(cashup.payments());
        for (CashupRow row : cashup.collectors()) {
            reply.addCollectors(CashupItem.newBuilder()
                    .setUserId(row.userId())
                    .setCollector(row.collector())
                    .setCash(row.cash().toPlainString())
                    .setTransfer(row.transfer().toPlainString())
                    .setTotal(row.total().toPlainString())
                    .setPayments(row.payments())
                    .setFirstReceipt(row.firstReceipt())
                    .setLastReceipt(row.lastReceipt()));
        }
        responseObserver.onNext(reply.build());
        responseObserver.onCompleted();
    }

    /**
     * Reads the month of a request.
     *
     * @param month the month as yyyy-MM text
     * @return the parsed month
     * @throws BadRequestException 400 VALIDATION_ERROR if the text is not a month like 2026-08
     */
    private static YearMonth parseMonth(String month) {
        try {
            return YearMonth.parse(month);
        } catch (DateTimeParseException e) {
            throw new BadRequestException("month", "must be a month like 2026-08");
        }
    }

    /**
     * Reads the date of a request.
     *
     * @param date the date as yyyy-MM-dd text
     * @return the parsed date
     * @throws BadRequestException 400 VALIDATION_ERROR if the text is not a date like 2026-08-31
     */
    private static LocalDate parseDate(String date) {
        try {
            return LocalDate.parse(date);
        } catch (DateTimeParseException e) {
            throw new BadRequestException("date", "must be a date like 2026-08-31");
        }
    }
}
