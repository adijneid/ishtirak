package org.example.ishtirak.client.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import org.example.ishtirak.client.component.Columns;
import org.example.ishtirak.client.component.ZoneComboBox;
import org.example.ishtirak.client.concurrent.Tasks;
import org.example.ishtirak.client.service.ReportService;
import org.example.ishtirak.client.service.Services;
import org.example.ishtirak.client.service.ZoneService;
import org.example.ishtirak.client.util.Format;
import org.example.ishtirak.common.report.ArrearsRow;

import java.math.BigDecimal;

/**
 * V9 Arrears: subscribers with an unpaid balance, largest first.
 * Uses ZoneService for the zone filter and ReportService for the report (gRPC).
 */
public class ArrearsController {
    private final ZoneService zoneService = Services.zones();
    private final ReportService reportService = Services.reports();

    @FXML
    private ZoneComboBox zoneBox;
    @FXML
    private Button refreshButton;
    @FXML
    private TableView<ArrearsRow> arrearsTable;
    @FXML
    private TableColumn<ArrearsRow, String> nameColumn;
    @FXML
    private TableColumn<ArrearsRow, String> phoneColumn;
    @FXML
    private TableColumn<ArrearsRow, String> zoneColumn;
    @FXML
    private TableColumn<ArrearsRow, String> unpaidColumn;
    @FXML
    private TableColumn<ArrearsRow, BigDecimal> balanceColumn;
    @FXML
    private Label totalLabel;

    /**
     * Called by the FXMLLoader after the @FXML fields are injected: sets up the table columns, makes a
     * change of zone reload the report, and loads the zones in the background. Filling the zone box
     * loads the report for the first time.
     */
    @FXML
    private void initialize() {
        Columns.text(nameColumn, ArrearsRow::subscriber);
        Columns.text(phoneColumn, ArrearsRow::phone);
        Columns.text(zoneColumn, ArrearsRow::zone);
        Columns.text(unpaidColumn, ArrearsRow::unpaidInvoices);
        Columns.figure(balanceColumn, ArrearsRow::balance, Format::lbp);
        // filling the zone box selects "All zones", which fires this listener and loads the report once
        zoneBox.valueProperty().addListener((obs, old, zone) -> handleRefresh());
        Tasks.run(zoneService::list, zoneBox::setZones, null);
    }

    /**
     * Refresh button, and every change of the zone filter: loads the arrears of the chosen zone (or of
     * all zones) in the background, then fills the table and the total line.
     */
    @FXML
    private void handleRefresh() {
        Integer zoneId = zoneBox.getZoneId();
        Tasks.run(() -> reportService.arrears(zoneId), rows -> {
            arrearsTable.getItems().setAll(rows);
            totalLabel.setText(ReportService.arrearsSummary(rows));
        }, null, refreshButton);
    }
}
