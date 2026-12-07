package org.example.ishtirak.client.service;

import org.example.ishtirak.client.api.ApiClient;
import org.example.ishtirak.client.api.ApiException;
import org.example.ishtirak.client.util.Format;
import org.example.ishtirak.common.audit.AuditEventResponse;
import org.example.ishtirak.common.dto.PageResponse;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The audit trail (administrator only): reads the events the server's Kafka consumer stored and
 * turns each one into a sentence for the Audit log screen.
 */
public class AuditService {
    /** Rows of one page of the audit log screen. */
    public static final int PAGE_SIZE = 25;
    /** First choice of the filter, meaning "no filter". */
    public static final String ALL_EVENTS = "All events";

    /** Label of each kind of event, by the name the server uses. */
    private static final Map<String, String> TYPE_LABELS = new LinkedHashMap<>();

    static {
        TYPE_LABELS.put("PAYMENT_RECORDED", "Payment recorded");
        TYPE_LABELS.put("INVOICE_VOIDED", "Invoice voided");
        TYPE_LABELS.put("BILLING_RUN_COMPLETED", "Billing run completed");
    }

    private final ApiClient rest;

    /**
     * Creates the service.
     *
     * @param rest REST client used for the calls
     */
    public AuditService(ApiClient rest) {
        this.rest = rest;
    }

    /**
     * Gives the choices of the filter of the screen.
     *
     * @return "All events" followed by the label of each kind of event
     */
    public static List<String> filters() {
        List<String> filters = new ArrayList<>();
        filters.add(ALL_EVENTS);
        filters.addAll(TYPE_LABELS.values());
        return filters;
    }

    /**
     * Reads one page of the audit trail, newest event first.
     *
     * @param filter one of {@link #filters()}
     * @param page   page number, starting at 0
     * @return the page with its position in the whole trail
     * @throws ApiException 403 FORBIDDEN for a collector, or the server cannot be reached
     */
    public PageResponse<AuditEventResponse> list(String filter, int page) {
        // the filter shows "Payment recorded"; the API expects PAYMENT_RECORDED and nothing for "all"
        String type = TYPE_LABELS.entrySet().stream()
                .filter(entry -> entry.getValue().equals(filter))
                .map(Map.Entry::getKey)
                .findFirst().orElse(null);
        return rest.getAuditEvents(type, page, PAGE_SIZE);
    }

    /**
     * Gives the name of a kind of event as shown to the user.
     *
     * @param type name used by the server, e.g. PAYMENT_RECORDED
     * @return the label, e.g. "Payment recorded"; the name itself for a kind this client does not know
     */
    public static String typeLabel(String type) {
        return TYPE_LABELS.getOrDefault(type, type);
    }

    /**
     * Describes an event in one sentence, from the facts it carries.
     *
     * @param event a line of the audit trail
     * @return e.g. "Receipt RC202611-000012: 100,000 LBP in cash on invoice 46, 250,000 LBP still owed"
     */
    public static String describe(AuditEventResponse event) {
        Map<String, Object> data = event.data();
        return switch (event.type()) {
            case "PAYMENT_RECORDED" -> "Receipt " + data.get("receiptNo") + ": " + lbp(data.get("amount")) + " in "
                    + ("TRANSFER".equals(data.get("method")) ? "transfer" : "cash") + " on invoice "
                    + data.get("invoiceId") + ", " + lbp(data.get("newBalance")) + " still owed";
            case "INVOICE_VOIDED" -> "Invoice " + data.get("invoiceId") + " (" + lbp(data.get("amountDue"))
                    + ") voided. Reason: " + data.get("reason");
            case "BILLING_RUN_COMPLETED" -> month(data.get("month")) + ": " + data.get("created")
                    + " invoices created (" + lbp(data.get("totalBilled")) + "), " + data.get("skipped")
                    + " already invoiced, " + data.get("missingReadings") + " meters without a reading";
            default -> String.valueOf(data);
        };
    }

    /**
     * Formats an amount of the event data, which JSON may deliver as an integer or a decimal number.
     *
     * @param amount the value from the event data, or null
     * @return the amount in LBP with thousands separators; empty if it is missing or not a number
     */
    private static String lbp(Object amount) {
        try {
            return amount == null ? "" : Format.lbp(new BigDecimal(amount.toString()));
        } catch (NumberFormatException e) {
            return "";
        }
    }

    /**
     * Formats the month of a billing run.
     *
     * @param month the value from the event data, expected as yyyy-MM
     * @return e.g. "October 2026"; the value as it is if it is not a month
     */
    private static String month(Object month) {
        try {
            return Format.month(YearMonth.parse(String.valueOf(month)));
        } catch (RuntimeException e) {
            return String.valueOf(month);
        }
    }
}
