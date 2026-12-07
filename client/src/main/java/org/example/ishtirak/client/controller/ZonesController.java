package org.example.ishtirak.client.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import org.example.ishtirak.client.component.Columns;
import org.example.ishtirak.client.component.Dialogs;
import org.example.ishtirak.client.component.FormErrors;
import org.example.ishtirak.client.component.FormValidator;
import org.example.ishtirak.client.concurrent.Tasks;
import org.example.ishtirak.client.service.Services;
import org.example.ishtirak.client.service.ZoneService;
import org.example.ishtirak.common.zone.ZoneResponse;

/**
 * V10 Zones: add, rename, delete, mark rural.
 * Uses ZoneService for the list and for every change.
 */
public class ZonesController {
    private final ZoneService zoneService = Services.zones();

    @FXML
    private TableView<ZoneResponse> zoneTable;
    @FXML
    private TableColumn<ZoneResponse, String> nameColumn;
    @FXML
    private TableColumn<ZoneResponse, String> ruralColumn;
    @FXML
    private TableColumn<ZoneResponse, String> countColumn;
    @FXML
    private Label formTitle;
    @FXML
    private TextField nameField;
    @FXML
    private Label nameError;
    @FXML
    private CheckBox ruralCheck;
    @FXML
    private Label messageLabel;
    @FXML
    private Button saveButton;
    @FXML
    private Button deleteButton;

    private FormErrors errors;
    private ZoneResponse editing;

    /**
     * Called by the FXMLLoader after the @FXML fields are injected: registers the error label of the
     * form, sets up the table columns, makes a selected row fill the form, empties the form and loads
     * the zones.
     */
    @FXML
    private void initialize() {
        errors = new FormErrors(messageLabel).field("name", nameError);
        Columns.text(nameColumn, ZoneResponse::name);
        Columns.text(ruralColumn, zone -> zone.isRural() ? "Rural (+ uplift)" : "Not rural");
        Columns.text(countColumn, ZoneResponse::subscriberCount);
        zoneTable.getSelectionModel().selectedItemProperty().addListener((obs, old, zone) -> edit(zone));
        handleNew();
        load();
    }

    /** Loads the zones in the background and fills the table. Called at the start and after a change. */
    private void load() {
        // no form here: a successful reload must not clear the "saved" message under the form
        Tasks.run(zoneService::list, zones -> zoneTable.getItems().setAll(zones), null);
    }

    /**
     * Called when the selection of the table changes: puts the zone in the form and enables Delete.
     *
     * @param zone the selected zone, or null when the selection is lost (the form is then left as it is)
     */
    private void edit(ZoneResponse zone) {
        errors.clear();
        editing = zone;
        if (zone == null) {
            return;
        }
        formTitle.setText("Edit zone");
        nameField.setText(zone.name());
        ruralCheck.setSelected(zone.isRural());
        deleteButton.setDisable(false);
    }

    /**
     * New button: clears the selection and empties the form for a new zone. Also called after a save
     * or a delete.
     */
    @FXML
    private void handleNew() {
        editing = null;
        zoneTable.getSelectionModel().clearSelection();
        formTitle.setText("New zone");
        nameField.clear();
        ruralCheck.setSelected(false);
        deleteButton.setDisable(true);
        errors.clear();
    }

    /**
     * "Save zone" button: validates the form, then creates or updates the zone in the background. On
     * success the form is emptied, a confirmation is shown and the list is reloaded.
     */
    @FXML
    private void handleSave() {
        String name = nameField.getText();
        boolean rural = ruralCheck.isSelected();
        FormValidator check = new FormValidator();
        check.required("name", name, "Type the name of the zone");
        check.maxLength("name", name, 60);
        if (!check.showOn(errors)) {
            return;
        }
        Integer id = editing == null ? null : editing.id();
        Tasks.run(() -> zoneService.save(id, name, rural), saved -> {
            handleNew();
            errors.success("Zone " + saved.name() + " saved.");
            load();
        }, errors, saveButton);
    }

    /**
     * Delete button: asks for a confirmation, then deletes the zone of the form in the background. On
     * success the form is emptied, a confirmation is shown and the list is reloaded. A zone that still
     * has subscribers is refused by the server and the reason is shown.
     */
    @FXML
    private void handleDelete() {
        ZoneResponse target = editing;
        if (target == null || !Dialogs.confirm("Delete zone", "Delete the zone " + target.name() + "?", "Delete zone")) {
            return;
        }
        Tasks.run(() -> {
            zoneService.delete(target.id());
            return target;
        }, deleted -> {
            handleNew();
            errors.success("Zone " + deleted.name() + " deleted.");
            load();
        }, errors, deleteButton);
    }
}
