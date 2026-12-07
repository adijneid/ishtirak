package org.example.ishtirak.client.controller;

import javafx.fxml.FXML;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import org.example.ishtirak.client.component.MonthPicker;
import org.example.ishtirak.client.concurrent.Tasks;
import org.example.ishtirak.client.service.ReportService;
import org.example.ishtirak.client.service.Services;
import org.example.ishtirak.client.util.Format;
import org.example.ishtirak.common.report.DashboardResponse;
import org.example.ishtirak.common.report.ZoneCollection;

import java.time.YearMonth;

/**
 * V2 Dashboard: month totals and collections per zone.
 * Uses ReportService for the figures (gRPC).
 */
public class DashboardController {
    private final ReportService reportService = Services.reports();

    @FXML
    private MonthPicker monthBox;
    @FXML
    private Button refreshButton;
    @FXML
    private Label billedLabel;
    @FXML
    private Label collectedLabel;
    @FXML
    private Label outstandingLabel;
    @FXML
    private Label rateLabel;
    @FXML
    private Label missingLabel;
    @FXML
    private BarChart<String, Number> zoneChart;

    /**
     * Called by the FXMLLoader after the @FXML fields are injected: makes a change of month reload the
     * dashboard, and loads the dashboard of the month shown.
     */
    @FXML
    private void initialize() {
        monthBox.valueProperty().addListener((obs, o, n) -> handleRefresh());
        handleRefresh();
    }

    /**
     * Refresh button, and every change of month: loads the dashboard of the chosen month in the
     * background.
     */
    @FXML
    private void handleRefresh() {
        YearMonth month = monthBox.getValue();
        Tasks.run(() -> reportService.dashboard(month), this::show, null, refreshButton);
    }

    /**
     * Success callback of the load: fills the totals and rebuilds the bar chart with one "Billed" and
     * one "Collected" bar per zone.
     *
     * @param d the figures of the month
     */
    private void show(DashboardResponse d) {
        billedLabel.setText(Format.lbp(d.billed()));
        collectedLabel.setText(Format.lbp(d.collected()));
        outstandingLabel.setText(Format.lbp(d.outstanding()));
        rateLabel.setText(d.collectionRate().toPlainString() + " %");
        missingLabel.setText(String.valueOf(d.missingReadings()));

        XYChart.Series<String, Number> billed = new XYChart.Series<>();
        billed.setName("Billed");
        XYChart.Series<String, Number> collected = new XYChart.Series<>();
        collected.setName("Collected");
        for (ZoneCollection zone : d.zones()) {
            billed.getData().add(new XYChart.Data<>(zone.zone(), zone.billed()));
            collected.getData().add(new XYChart.Data<>(zone.zone(), zone.collected()));
        }
        zoneChart.getData().setAll(billed, collected);
        zoneChart.setTitle("Collections per zone, " + Format.month(d.month()) + " (LBP)");
    }
}
