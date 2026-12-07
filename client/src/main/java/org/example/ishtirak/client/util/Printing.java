package org.example.ishtirak.client.util;

import javafx.print.PageLayout;
import javafx.print.PrinterJob;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.scene.transform.Scale;
import org.example.ishtirak.client.component.Dialogs;
import org.example.ishtirak.client.navigation.SceneManager;
import org.example.ishtirak.common.invoice.InvoiceResponse;
import org.example.ishtirak.common.payment.PaymentResponse;
import org.example.ishtirak.common.report.CashupResponse;
import org.example.ishtirak.common.report.CashupRow;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Printed documents: payment receipt, invoice and daily cash-up sheet.
 * <p>
 * The content of each document is built by a pure method that returns its lines ({@link Line}), so it can be
 * unit-tested without a printer. {@link #document} lays the lines out as a JavaFX node, and {@link #print}
 * sends that node to a printer with JavaFX's own PrinterJob (no extra library). On Windows,
 * "Microsoft Print to PDF" turns any document into a PDF file.
 */
public final class Printing {
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.ENGLISH);

    /**
     * One printed line: a label and its value, or a section heading when value is null.
     *
     * @param label text of the left column, or the text of the heading
     * @param value text of the right column; null for a section heading
     */
    public record Line(String label, String value) {
        /**
         * Makes a section heading.
         *
         * @param text text of the heading
         * @return a line with that label and no value
         */
        static Line heading(String text) {
            return new Line(text, null);
        }

        /**
         * Tells a section heading from a normal line.
         *
         * @return true if the line has no value, so it is printed as a heading over both columns
         */
        boolean isHeading() {
            return value == null;
        }
    }

    /** Not instantiated: the class only has static methods. */
    private Printing() {
    }

    // ---------------- document contents (pure, unit-tested) ----------------

    /**
     * Receipt handed to the subscriber after a payment at the counter.
     *
     * @param payment   the server's answer: receipt number and what is still owed on the invoice
     * @param invoice   the invoice that was paid (subscriber, zone, meter and billing month)
     * @param amount    amount paid, in LBP
     * @param method    "CASH" or "TRANSFER"; printed as "Cash" or "Transfer"
     * @param collector full name of the user who received the payment
     * @param paidAt    date and time of the payment
     * @return the lines of the receipt, in printing order
     */
    public static List<Line> receiptLines(PaymentResponse payment, InvoiceResponse invoice, BigDecimal amount,
                                          String method, String collector, LocalDateTime paidAt) {
        List<Line> lines = new ArrayList<>();
        lines.add(new Line("Receipt no.", payment.receiptNo()));
        lines.add(new Line("Date", paidAt.format(DATE_TIME)));
        lines.add(new Line("Subscriber", invoice.subscriber()));
        lines.add(new Line("Zone", invoice.zone()));
        lines.add(new Line("Meter", invoice.meterSerial()));
        lines.add(new Line("Invoice", Format.month(invoice.month())));
        lines.add(new Line("Amount paid", Format.lbp(amount)));
        lines.add(new Line("Method", Format.capitalize(method.toLowerCase(Locale.ROOT))));
        lines.add(new Line("Still owed on this invoice", Format.lbp(payment.newBalance())));
        lines.add(new Line("Received by", collector));
        return lines;
    }

    /**
     * One monthly invoice, as stored when it was issued (amounts never change afterwards).
     *
     * @param invoice the invoice to print
     * @param phone   phone number of the subscriber, or null to print "-"
     * @return the lines of the invoice, in printing order; the void reason is added for a void invoice
     */
    public static List<Line> invoiceLines(InvoiceResponse invoice, String phone) {
        List<Line> lines = new ArrayList<>();
        lines.add(new Line("Invoice no.", String.valueOf(invoice.id())));
        lines.add(new Line("Billing month", Format.month(invoice.month())));
        lines.add(new Line("Issued", invoice.issuedAt().format(DATE_TIME)));
        lines.add(Line.heading("Subscriber"));
        lines.add(new Line("Name", invoice.subscriber()));
        lines.add(new Line("Phone", phone == null ? "-" : phone));
        lines.add(new Line("Zone", invoice.zone()));
        lines.add(new Line("Meter", invoice.meterSerial()));
        lines.add(Line.heading("Amounts (LBP)"));
        lines.add(new Line("Consumption", Format.kwh(invoice.kwh()) + " kWh"));
        lines.add(new Line("Amount due", Format.lbp(invoice.amountDue())));
        lines.add(new Line("Paid", Format.lbp(invoice.paid())));
        lines.add(new Line("Balance", Format.lbp(invoice.balance())));
        lines.add(new Line("Status", Format.capitalize(invoice.status().name().toLowerCase(Locale.ROOT))));
        if (invoice.voidReason() != null) {
            lines.add(new Line("Void reason", invoice.voidReason()));
        }
        return lines;
    }

    /**
     * End-of-day sheet: what each collector received, with room for the hand-over signatures.
     *
     * @param cashup the cash-up of one day, as returned by the server
     * @return the totals of the day, then one section per collector; a single heading says so when no payment
     *         was recorded
     */
    public static List<Line> cashupLines(CashupResponse cashup) {
        List<Line> lines = new ArrayList<>();
        lines.add(new Line("Day", cashup.date().format(DATE)));
        lines.add(new Line("Cash to hand over", Format.lbp(cashup.cash())));
        lines.add(new Line("Transfers", Format.lbp(cashup.transfer())));
        lines.add(new Line("Total collected", Format.lbp(cashup.total())));
        lines.add(new Line("Payments", String.valueOf(cashup.payments())));
        for (CashupRow row : cashup.collectors()) {
            lines.add(Line.heading(row.collector()));
            lines.add(new Line("Cash", Format.lbp(row.cash())));
            lines.add(new Line("Transfers", Format.lbp(row.transfer())));
            lines.add(new Line("Total", Format.lbp(row.total())));
            lines.add(new Line("Payments", row.payments() + " (receipts " + row.firstReceipt() + " to " + row.lastReceipt() + ")"));
            lines.add(new Line("Cash handed over, signature", "______________________"));
        }
        if (cashup.collectors().isEmpty()) {
            lines.add(Line.heading("No payment was recorded on this day."));
        }
        return lines;
    }

    // ---------------- layout and printing (JavaFX) ----------------

    /**
     * Lays out a document: title, subtitle, then the lines as a two-column grid.
     *
     * @param title    title of the document, e.g. "Payment receipt"
     * @param subtitle line under the title; left out when null or blank
     * @param lines    the content, as built by receiptLines, invoiceLines or cashupLines
     * @return the page as a JavaFX node, 480 pixels wide, with a "Printed" date at the bottom
     */
    public static VBox document(String title, String subtitle, List<Line> lines) {
        VBox page = new VBox(10);
        page.setStyle("-fx-padding: 24; -fx-background-color: white; -fx-font-family: 'Segoe UI', sans-serif;");
        page.setPrefWidth(480);

        Label brand = new Label("Ishtirak - neighbourhood generator");
        brand.setStyle("-fx-font-size: 11px; -fx-text-fill: #555555;");
        Label heading = new Label(title);
        heading.setStyle("-fx-font-size: 20px; -fx-font-weight: bold;");
        page.getChildren().addAll(brand, heading);
        if (subtitle != null && !subtitle.isBlank()) {
            Label sub = new Label(subtitle);
            sub.setStyle("-fx-font-size: 12px; -fx-text-fill: #333333;");
            page.getChildren().add(sub);
        }

        GridPane grid = new GridPane();
        grid.setHgap(18);
        grid.setVgap(5);
        int row = 0;
        for (Line line : lines) {
            if (line.isHeading()) {
                Label section = new Label(line.label());
                section.setStyle("-fx-font-size: 13px; -fx-font-weight: bold; -fx-padding: 10 0 2 0;");
                grid.add(section, 0, row++, 2, 1);
            } else {
                Label label = new Label(line.label());
                label.setStyle("-fx-text-fill: #444444;");
                Label value = new Label(line.value());
                value.setStyle("-fx-font-weight: bold;");
                value.setWrapText(true);
                grid.add(label, 0, row);
                grid.add(value, 1, row++);
            }
        }
        page.getChildren().add(grid);

        Label footer = new Label("Printed " + LocalDateTime.now().format(DATE_TIME));
        footer.setStyle("-fx-font-size: 10px; -fx-text-fill: #777777; -fx-padding: 14 0 0 0;");
        page.getChildren().add(footer);
        return page;
    }

    /**
     * Shows the printer dialog and prints the node on one page, scaled down if it is wider than the paper.
     * Returns true when the page was sent to the printer.
     * Must be called on the JavaFX Application Thread. Failures are shown in a dialog, not thrown.
     *
     * @param jobName name of the print job, shown in the printer queue
     * @param page    the node to print, e.g. the result of {@link #document}
     * @return true if the page was printed; false if no printer is installed, the user cancelled the dialog
     *         or the printer refused the page
     */
    public static boolean print(String jobName, Node page) {
        PrinterJob job = PrinterJob.createPrinterJob();
        if (job == null) {
            Dialogs.alert(Alert.AlertType.WARNING, "No printer",
                    "No printer is installed on this computer. On Windows, add \"Microsoft Print to PDF\" to save "
                            + "documents as PDF files.");
            return false;
        }
        job.getJobSettings().setJobName(jobName);
        if (!job.showPrintDialog(SceneManager.getStage())) {
            job.cancelJob();
            return false;
        }
        // a node must be in a scene for CSS and layout to be computed before printing
        new Scene(new Group(page));
        page.applyCss();
        if (page instanceof javafx.scene.Parent parent) {
            parent.layout();
        }
        PageLayout layout = job.getJobSettings().getPageLayout();
        double width = page.getBoundsInParent().getWidth();
        double height = page.getBoundsInParent().getHeight();
        double scale = Math.min(1.0, Math.min(layout.getPrintableWidth() / width, layout.getPrintableHeight() / height));
        if (scale < 1.0) {
            page.getTransforms().add(new Scale(scale, scale));
        }
        boolean printed = job.printPage(page);
        if (printed) {
            job.endJob();
        } else {
            job.cancelJob();
            Dialogs.alert(Alert.AlertType.ERROR, "Printing failed", "The document could not be printed. Check the printer and try again.");
        }
        return printed;
    }
}
