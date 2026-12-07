package org.example.ishtirak.client.service;

import org.example.ishtirak.client.api.ApiException;
import org.example.ishtirak.client.api.GrpcClient;
import org.example.ishtirak.client.util.Format;
import org.example.ishtirak.common.report.ArrearsRow;
import org.example.ishtirak.common.report.CashupResponse;
import org.example.ishtirak.common.report.CashupRow;
import org.example.ishtirak.common.report.DashboardResponse;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/** The admin reports; all three come over gRPC. */
public class ReportService {
    private final GrpcClient grpc;

    /**
     * Creates the service. Called once, by {@link Services}.
     *
     * @param grpc gRPC client used for the calls
     */
    public ReportService(GrpcClient grpc) {
        this.grpc = grpc;
    }

    /**
     * Loads the dashboard of a month.
     *
     * @param month month of the dashboard
     * @return billed, collected and outstanding amounts of the month, in total and per zone
     * @throws ApiException if the server refuses the call or cannot be reached
     */
    public DashboardResponse dashboard(YearMonth month) {
        return grpc.getDashboard(month);
    }

    /**
     * Loads the arrears report.
     *
     * @param zoneId zone to report on, or null for all zones
     * @return the subscribers who still owe money, largest balance first
     * @throws ApiException 404 NOT_FOUND (unknown zone), or the server cannot be reached
     */
    public List<ArrearsRow> arrears(Integer zoneId) {
        return grpc.getArrears(zoneId);
    }

    /**
     * Loads the daily cash-up.
     *
     * @param date day of the cash-up
     * @return the cash and transfer totals each collector received on that day
     * @throws ApiException if the server refuses the call or cannot be reached
     */
    public CashupResponse cashup(LocalDate date) {
        return grpc.getCashup(date);
    }

    /**
     * Adds up the balances of the arrears list. Makes no call to the server.
     *
     * @param rows the arrears list
     * @return the line under the list, e.g. "15 subscribers owe 4,250,000 LBP"
     */
    public static String arrearsSummary(List<ArrearsRow> rows) {
        BigDecimal total = rows.stream().map(ArrearsRow::balance).reduce(BigDecimal.ZERO, BigDecimal::add);
        return rows.size() + " subscribers owe " + Format.lbp(total);
    }

    /**
     * Writes the receipt numbers of one cash-up line as text. Makes no call to the server.
     *
     * @param row one collector of the cash-up
     * @return the receipts the collector issued: one number, or "first to last"
     */
    public static String receiptRange(CashupRow row) {
        return row.firstReceipt().equals(row.lastReceipt())
                ? row.firstReceipt() : row.firstReceipt() + " to " + row.lastReceipt();
    }
}
