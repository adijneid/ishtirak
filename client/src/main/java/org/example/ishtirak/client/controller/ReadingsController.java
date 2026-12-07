package org.example.ishtirak.client.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import org.example.ishtirak.client.component.Columns;
import org.example.ishtirak.client.component.MonthPicker;
import org.example.ishtirak.client.component.ReadingInputCell;
import org.example.ishtirak.client.component.ReadingTableRow;
import org.example.ishtirak.client.component.ZoneComboBox;
import org.example.ishtirak.client.concurrent.Tasks;
import org.example.ishtirak.client.model.ReadingRow;
import org.example.ishtirak.client.model.ReadingSheet;
import org.example.ishtirak.client.service.ReadingService;
import org.example.ishtirak.client.service.Services;
import org.example.ishtirak.client.service.ZoneService;
import org.example.ishtirak.client.util.Format;

import java.time.YearMonth;

/**
 * V5 Monthly readings: a whole zone on one screen. Rows turn red when rejected, amber on a
 * consumption warning; invoiced rows are locked. The server validates every row.
 * Uses ZoneService for the zone box and ReadingService to load and save the grid.
 */
public class ReadingsController {
    private final ZoneService zoneService = Services.zones();
    private final ReadingService readingService = Services.readings();

    @FXML
    private MonthPicker monthBox;
    @FXML
    private ZoneComboBox zoneBox;
    @FXML
    private Button loadButton;
    @FXML
    private Button saveButton;
    @FXML
    private TableView<ReadingRow> readingTable;
    @FXML
    private TableColumn<ReadingRow, String> subscriberColumn;
    @FXML
    private TableColumn<ReadingRow, String> meterColumn;
    @FXML
    private TableColumn<ReadingRow, String> ampColumn;
    @FXML
    private TableColumn<ReadingRow, String> previousColumn;
    @FXML
    private TableColumn<ReadingRow, String> currentColumn;
    @FXML
    private TableColumn<ReadingRow, String> noteColumn;
    @FXML
    private Label summaryLabel;

    /**
     * Called by the FXMLLoader after the @FXML fields are injected: sets up the columns, makes the
     * Current column editable with ReadingInputCell, installs the row that colours itself
     * (ReadingTableRow), makes a change of month or zone reload the grid, and loads the zones in the
     * background. Once the zones are there, the grid of the first zone is loaded.
     */
    @FXML
    private void initialize() {
        Columns.text(subscriberColumn, row -> row.getSheet().subscriber());
        Columns.text(meterColumn, row -> row.getSheet().meterSerial());
        Columns.text(ampColumn, row -> row.getSheet().amperage() + " A");
        Columns.text(previousColumn, row -> Format.kwh(row.getSheet().previousReading()));
        previousColumn.getStyleClass().add("figure");

        // reusable cells: the editable reading and the row that colours itself after its state
        currentColumn.setCellValueFactory(cell -> cell.getValue().inputProperty());
        currentColumn.setCellFactory(column -> new ReadingInputCell());
        currentColumn.setOnEditCommit(event -> event.getRowValue().type(event.getNewValue()));
        currentColumn.getStyleClass().add("figure");
        noteColumn.setCellValueFactory(cell -> cell.getValue().noteProperty());
        readingTable.setEditable(true);
        readingTable.setRowFactory(table -> new ReadingTableRow());

        monthBox.valueProperty().addListener((obs, old, month) -> handleLoad());
        zoneBox.valueProperty().addListener((obs, old, zone) -> {
            if (zone != null && old != null) {
                handleLoad();
            }
        });
        Tasks.run(zoneService::list, zones -> {
            zoneBox.setZones(zones);
            if (!zones.isEmpty()) {
                handleLoad();
            }
        }, null);
    }

    /**
     * "Load zone" button, and every change of month or zone: loads the reading sheet of the chosen
     * zone and month in the background. Asks for a zone if none is chosen.
     */
    @FXML
    private void handleLoad() {
        YearMonth month = monthBox.getValue();
        Integer zoneId = zoneBox.getZoneId();
        if (zoneId == null) {
            summaryLabel.setText("Choose a zone.");
            return;
        }
        Tasks.run(() -> readingService.load(month, zoneId), this::show, null, loadButton, saveButton);
    }

    /**
     * "Save readings" button: ends the edit in progress, collects the changed rows (rows that are not
     * numbers turn red and are not sent), then saves the batch in the background and shows the
     * reloaded grid. If nothing can be sent, only a message is shown.
     */
    @FXML
    private void handleSave() {
        // closes a cell still being edited; its cancelEdit() keeps the typed value in the row
        readingTable.edit(-1, null);
        YearMonth month = monthBox.getValue();
        Integer zoneId = zoneBox.getZoneId();
        if (zoneId == null) {
            return;
        }
        // client-side validation: rows that are not numbers turn red and are not sent
        ReadingService.Batch batch = readingService.collect(readingTable.getItems());
        if (batch.isEmpty()) {
            summaryLabel.setText(batch.emptyMessage());
            return;
        }
        Tasks.run(() -> readingService.save(month, zoneId, batch), this::show, null, saveButton, loadButton);
    }

    /**
     * Success callback of a load or a save: fills the grid and the summary line.
     *
     * @param sheet the rows of the grid and the sentence that sums them up
     */
    private void show(ReadingSheet sheet) {
        readingTable.getItems().setAll(sheet.rows());
        summaryLabel.setText(sheet.summary());
    }
}
