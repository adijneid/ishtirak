package org.example.ishtirak.client.controller;

import javafx.concurrent.Task;
import javafx.concurrent.WorkerStateEvent;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import org.example.ishtirak.client.component.Columns;
import org.example.ishtirak.client.component.Dialogs;
import org.example.ishtirak.client.component.MonthPicker;
import org.example.ishtirak.client.concurrent.Tasks;
import org.example.ishtirak.client.service.BillingService;
import org.example.ishtirak.client.service.Services;
import org.example.ishtirak.client.util.Format;
import org.example.ishtirak.common.billing.BillingRunResponse;
import org.example.ishtirak.common.billing.MissingReading;

import java.time.YearMonth;

/**
 * V7 Billing run: preview missing readings, confirm, then follow the run live (gRPC server streaming,
 * with a progress bar and a Cancel button) and show its summary.
 * Uses BillingService for the preview and for the run.
 */
public class BillingRunController {
    private final BillingService billingService = Services.billing();

    @FXML
    private MonthPicker monthBox;
    @FXML
    private Button checkButton;
    @FXML
    private Button runButton;
    @FXML
    private Label previewLabel;
    @FXML
    private Label resultLabel;
    @FXML
    private HBox progressBox;
    @FXML
    private ProgressBar progressBar;
    @FXML
    private Label progressLabel;
    @FXML
    private Button cancelButton;
    @FXML
    private TableView<MissingReading> missingTable;
    @FXML
    private TableColumn<MissingReading, String> zoneColumn;
    @FXML
    private TableColumn<MissingReading, String> subscriberColumn;
    @FXML
    private TableColumn<MissingReading, String> meterColumn;

    /**
     * Called by the FXMLLoader after the @FXML fields are injected: sets up the columns of the missing
     * readings table, hides the progress row, makes a change of month run the check again, and runs
     * the check for the month shown.
     */
    @FXML
    private void initialize() {
        Columns.text(zoneColumn, MissingReading::zone);
        Columns.text(subscriberColumn, MissingReading::subscriber);
        Columns.text(meterColumn, MissingReading::meterSerial);
        showProgress(false);
        monthBox.valueProperty().addListener((obs, old, month) -> {
            resultLabel.setText("");
            handleCheck();
        });
        handleCheck();
    }

    /**
     * "Check readings" button, and every change of month: loads the preview in the background and
     * lists the meters without a reading, so the administrator knows what the run will leave out.
     */
    @FXML
    private void handleCheck() {
        YearMonth month = monthBox.getValue();
        Tasks.run(() -> billingService.preview(month), preview -> {
            missingTable.getItems().setAll(preview.missing());
            previewLabel.setText(preview.summary());
        }, null, checkButton, runButton);
    }

    /**
     * "Generate invoices" button: asks for a confirmation, then starts the run in the background and
     * follows it live. The progress bar and its label are bound to the task, and the Cancel button
     * stops it. The summary is shown when the run ends.
     */
    @FXML
    private void handleRun() {
        YearMonth month = monthBox.getValue();
        if (!Dialogs.confirm("Run billing", "Generate the invoices of " + Format.month(month)
                + "? Readings that are already invoiced are skipped, and the month's tariff will be locked.", "Generate invoices")) {
            return;
        }
        resultLabel.setText("");
        // gRPC server streaming: every message of the stream moves the progress bar
        Task<BillingRunResponse> task = Tasks.runWithProgress(progress -> billingService.run(month, progress),
                this::showResult, null, runButton, checkButton, monthBox);

        progressBar.progressProperty().bind(task.progressProperty());
        progressLabel.textProperty().bind(task.messageProperty());
        cancelButton.setOnAction(event -> task.cancel());
        showProgress(true);
        // whatever the outcome (done, failed or cancelled), the progress row goes away with the task
        task.runningProperty().addListener((obs, was, running) -> {
            if (!running) {
                showProgress(false);
            }
        });
        task.addEventHandler(WorkerStateEvent.WORKER_STATE_CANCELLED, event ->
                previewLabel.setText("The billing run was cancelled. No invoice was created."));
    }

    /**
     * Shows or hides the progress row (bar, label and Cancel button). Hiding it also removes the
     * bindings to the finished task.
     *
     * @param visible true while a run is in progress
     */
    private void showProgress(boolean visible) {
        if (!visible) {
            progressBar.progressProperty().unbind();
            progressLabel.textProperty().unbind();
        }
        progressBox.setVisible(visible);
        progressBox.setManaged(visible);
    }

    /**
     * Success callback of the run: shows its summary and the meters that were left out.
     *
     * @param run the summary sent by the server at the end of the run
     */
    private void showResult(BillingRunResponse run) {
        resultLabel.setText(BillingService.summary(run));
        missingTable.getItems().setAll(run.missingReadings());
        previewLabel.setText("");
    }
}
