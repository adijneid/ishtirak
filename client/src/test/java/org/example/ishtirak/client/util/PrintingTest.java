package org.example.ishtirak.client.util;

import org.example.ishtirak.common.invoice.InvoiceResponse;
import org.example.ishtirak.common.invoice.InvoiceStatus;
import org.example.ishtirak.common.payment.PaymentResponse;
import org.example.ishtirak.common.report.CashupResponse;
import org.example.ishtirak.common.report.CashupRow;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/** The content of the printed documents (the JavaFX layout and the printer itself are not unit-tested). */
class PrintingTest {

    private static final InvoiceResponse INVOICE = new InvoiceResponse(44, 22, "Rana Sfeir", "Ehden", YearMonth.of(2026, 11),
            "MTR-DEMO-004", new BigDecimal("50.0"), new BigDecimal("3750000"), new BigDecimal("1000000"),
            new BigDecimal("2750000"), InvoiceStatus.PARTIAL, LocalDateTime.of(2026, 11, 2, 20, 43), null);

    /** label -> value of the non-heading lines. */
    private static Map<String, String> values(List<Printing.Line> lines) {
        return lines.stream().filter(l -> l.value() != null)
                .collect(Collectors.toMap(Printing.Line::label, Printing.Line::value, (a, b) -> a));
    }

    @Test
    void receiptShowsTheReceiptNumberAmountAndRemainingBalance() {
        PaymentResponse payment = new PaymentResponse(29, "RC202611-000001", new BigDecimal("2750000"));
        List<Printing.Line> lines = Printing.receiptLines(payment, INVOICE, new BigDecimal("1000000"), "CASH",
                "Field Collector", LocalDateTime.of(2026, 11, 2, 20, 45));
        Map<String, String> v = values(lines);
        assertEquals("RC202611-000001", v.get("Receipt no."));
        assertEquals("2 Nov 2026, 20:45", v.get("Date"));
        assertEquals("Rana Sfeir", v.get("Subscriber"));
        assertEquals("November 2026", v.get("Invoice"));
        assertEquals("1,000,000 LBP", v.get("Amount paid"));
        assertEquals("Cash", v.get("Method"));
        assertEquals("2,750,000 LBP", v.get("Still owed on this invoice"));
        assertEquals("Field Collector", v.get("Received by"));
        assertEquals("Receipt no.", lines.get(0).label(), "the receipt number comes first");
    }

    @Test
    void invoiceShowsTheStoredAmountsAndTheVoidReasonOnlyWhenVoid() {
        Map<String, String> v = values(Printing.invoiceLines(INVOICE, "03 710 104"));
        assertEquals("44", v.get("Invoice no."));
        assertEquals("50.0 kWh", v.get("Consumption"));
        assertEquals("3,750,000 LBP", v.get("Amount due"));
        assertEquals("1,000,000 LBP", v.get("Paid"));
        assertEquals("2,750,000 LBP", v.get("Balance"));
        assertEquals("Partial", v.get("Status"));
        assertEquals("03 710 104", v.get("Phone"));
        assertFalse(v.containsKey("Void reason"));

        InvoiceResponse voided = new InvoiceResponse(45, 22, "Rana Sfeir", "Ehden", YearMonth.of(2026, 10), "M",
                BigDecimal.ONE, BigDecimal.TEN, BigDecimal.ZERO, BigDecimal.ZERO, InvoiceStatus.VOID,
                LocalDateTime.of(2026, 10, 30, 9, 0), "Wrong reading");
        assertEquals("Wrong reading", values(Printing.invoiceLines(voided, null)).get("Void reason"));
        assertEquals("-", values(Printing.invoiceLines(voided, null)).get("Phone"));
    }

    @Test
    void cashupHasTotalsAndOneSectionWithASignatureLinePerCollector() {
        CashupResponse cashup = new CashupResponse(LocalDate.of(2026, 11, 2),
                new BigDecimal("450000"), new BigDecimal("200000"), new BigDecimal("650000"), 4, List.of(
                new CashupRow(2, "Field Collector", new BigDecimal("400000"), new BigDecimal("200000"),
                        new BigDecimal("600000"), 3, "RC202611-000001", "RC202611-000003"),
                new CashupRow(1, "Operator Admin", new BigDecimal("50000"), BigDecimal.ZERO,
                        new BigDecimal("50000"), 1, "RC202611-000004", "RC202611-000004")));
        List<Printing.Line> lines = Printing.cashupLines(cashup);

        Map<String, String> totals = values(lines.subList(0, 5));
        assertEquals("Monday 2 November 2026", totals.get("Day"));
        assertEquals("450,000 LBP", totals.get("Cash to hand over"));
        assertEquals("650,000 LBP", totals.get("Total collected"));

        List<String> headings = lines.stream().filter(l -> l.value() == null).map(Printing.Line::label).toList();
        assertEquals(List.of("Field Collector", "Operator Admin"), headings);
        assertEquals(2, lines.stream().filter(l -> l.label().startsWith("Cash handed over")).count());
        assertTrue(lines.stream().anyMatch(l -> "3 (receipts RC202611-000001 to RC202611-000003)".equals(l.value())));
    }

    @Test
    void emptyCashupSaysSo() {
        CashupResponse empty = new CashupResponse(LocalDate.of(2026, 1, 15), BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, 0, List.of());
        List<Printing.Line> lines = Printing.cashupLines(empty);
        assertEquals("No payment was recorded on this day.", lines.get(lines.size() - 1).label());
        assertEquals("0 LBP", values(lines).get("Cash to hand over"));
    }
}
