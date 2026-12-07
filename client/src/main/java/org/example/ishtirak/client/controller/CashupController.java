package org.example.ishtirak.client.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import org.example.ishtirak.client.component.Columns;
import org.example.ishtirak.client.concurrent.Tasks;
import org.example.ishtirak.client.service.ReportService;
import org.example.ishtirak.client.service.Services;
import org.example.ishtirak.client.util.Format;
import org.example.ishtirak.client.util.Printing;
import org.example.ishtirak.common.report.CashupResponse;
import org.example.ishtirak.common.report.CashupRow;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Daily cash-up (admin): what each collector received on the chosen day, split into cash and transfers,
 * with the receipt range, so the operator can check the cash handed over.
 * Uses ReportService for the report (gRPC) and Printing for the printed sheet.
 */
public class CashupController {
    private final ReportService reportService = Services.reports();

    @FXML
    private DatePicker datePicker;
    @FXML
    private Button refreshButton;
    @FXML
    private Button printButton;
    @FXML
    private Label cashLabel;
    @FXML
    private Label transferLabel;
    @FXML
    private Label totalLabel;
    @FXML
    private Label countLabel;
    @FXML
    private TableView<CashupRow> cashupTable;
    @FXML
    private TableColumn<CashupRow, String> collectorColumn;
    @FXML
    private TableColumn<CashupRow, BigDecimal> cashColumn;
    @FXML
    private TableColumn<CashupRow, BigDecimal> transferColumn;
    @FXML
    private TableColumn<CashupRow, BigDecimal> totalColumn;
    @FXML
    private TableColumn<CashupRow, String> paymentsColumn;
    @FXML
    private TableColumn<CashupRow, String> receiptsColumn;

    /** The report on screen, printed by "Print cash-up sheet". */
    private CashupResponse shown;

    /**
     * Called by the FXMLLoader after the @FXML fields are injected: sets up the table columns,
     * disables printing until a report is shown, sets the date to today, makes a change of date reload
     * the report, and loads the report of today.
     */
    @FXML
    private void initialize() {
        Columns.text(collectorColumn, CashupRow::collector);
        Columns.figure(cashColumn, CashupRow::cash, Format::lbp);
        Columns.figure(transferColumn, CashupRow::transfer, Format::lbp);
        Columns.figure(totalColumn, CashupRow::total, Format::lbp);
        Columns.text(paymentsColumn, CashupRow::payments);
        Columns.text(receiptsColumn, ReportService::receiptRange);
        printButton.setDisable(true);
        datePicker.setValue(LocalDate.now());
        datePicker.valueProperty().addListener((obs, o, n) -> handleRefresh());
        handleRefresh();
    }

    /**
     * Refresh button, and every change of the date: loads the cash-up of the chosen day in the
     * background. Does nothing while no date is chosen.
     */
    @FXML
    private void handleRefresh() {
        LocalDate date = datePicker.getValue();
        if (date == null) {
            return;
        }
        Tasks.run(() -> reportService.cashup(date), this::show, null, refreshButton);
    }

    /**
     * Success callback of the load: fills the totals and the table, keeps the report for printing and
     * enables the print button.
     *
     * @param cashup the cash-up of the chosen day
     */
    private void show(CashupResponse cashup) {
        shown = cashup;
        cashLabel.setText(Format.lbp(cashup.cash()));
        transferLabel.setText(Format.lbp(cashup.transfer()));
        totalLabel.setText(Format.lbp(cashup.total()));
        countLabel.setText(String.valueOf(cashup.payments()));
        cashupTable.getItems().setAll(cashup.collectors());
        printButton.setDisable(false);
    }

    /**
     * "Print cash-up sheet" button: prints the report on screen. Does nothing if no report was loaded.
     */
    @FXML
    private void handlePrint() {
        if (shown != null) {
            Printing.print("Ishtirak cash-up " + shown.date(),
                    Printing.document("Daily cash-up", null, Printing.cashupLines(shown)));
        }
    }
}
