package org.example.ishtirak.client;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import org.example.ishtirak.common.dto.CashupResponse;
import org.example.ishtirak.common.dto.CashupRow;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Daily cash-up (admin): what each collector received on the chosen day, split into cash and transfers,
 * with the receipt range, so the operator can check the cash handed over. Calls GET /api/reports/cashup.
 */
public class CashupController {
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

    @FXML
    private void initialize() {
        Ui.column(collectorColumn, CashupRow::collector);
        Ui.figure(cashColumn, CashupRow::cash, Ui::lbp);
        Ui.figure(transferColumn, CashupRow::transfer, Ui::lbp);
        Ui.figure(totalColumn, CashupRow::total, Ui::lbp);
        Ui.column(paymentsColumn, CashupRow::payments);
        Ui.column(receiptsColumn, r -> r.firstReceipt().equals(r.lastReceipt())
                ? r.firstReceipt() : r.firstReceipt() + " to " + r.lastReceipt());
        printButton.setDisable(true);
        datePicker.setValue(LocalDate.now());
        datePicker.valueProperty().addListener((obs, o, n) -> handleRefresh());
        handleRefresh();
    }

    @FXML
    private void handleRefresh() {
        LocalDate date = datePicker.getValue();
        if (date == null) {
            return;
        }
        Ui.run(() -> ApiClient.get().getCashup(date), this::show, null, refreshButton);
    }

    private void show(CashupResponse cashup) {
        shown = cashup;
        cashLabel.setText(Ui.lbp(cashup.cash()));
        transferLabel.setText(Ui.lbp(cashup.transfer()));
        totalLabel.setText(Ui.lbp(cashup.total()));
        countLabel.setText(String.valueOf(cashup.payments()));
        cashupTable.getItems().setAll(cashup.collectors());
        printButton.setDisable(false);
    }

    @FXML
    private void handlePrint() {
        if (shown != null) {
            Printing.print("Ishtirak cash-up " + shown.date(),
                    Printing.document("Daily cash-up", null, Printing.cashupLines(shown)));
        }
    }
}
