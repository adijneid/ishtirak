package org.example.ishtirak.client.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import org.example.ishtirak.client.component.Columns;
import org.example.ishtirak.client.component.Dialogs;
import org.example.ishtirak.client.component.FormErrors;
import org.example.ishtirak.client.component.FormValidator;
import org.example.ishtirak.client.component.MonthPicker;
import org.example.ishtirak.client.concurrent.Tasks;
import org.example.ishtirak.client.service.Services;
import org.example.ishtirak.client.service.TariffService;
import org.example.ishtirak.client.util.Format;
import org.example.ishtirak.common.tariff.TariffRequest;
import org.example.ishtirak.common.tariff.TariffResponse;

import java.math.BigDecimal;

/**
 * V6 Tariffs: the ministry's monthly values; invoiced months are read-only.
 * Uses TariffService for the list and for every change.
 */
public class TariffsController {
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final TariffService tariffService = Services.tariffs();

    @FXML
    private TableView<TariffResponse> tariffTable;
    @FXML
    private TableColumn<TariffResponse, String> monthColumn;
    @FXML
    private TableColumn<TariffResponse, BigDecimal> priceColumn;
    @FXML
    private TableColumn<TariffResponse, BigDecimal> fee5Column;
    @FXML
    private TableColumn<TariffResponse, BigDecimal> fee10Column;
    @FXML
    private TableColumn<TariffResponse, BigDecimal> extraColumn;
    @FXML
    private TableColumn<TariffResponse, BigDecimal> upliftColumn;
    @FXML
    private TableColumn<TariffResponse, String> lockedColumn;

    @FXML
    private Label formTitle;
    @FXML
    private GridPane form;
    @FXML
    private MonthPicker monthBox;
    @FXML
    private TextField priceField;
    @FXML
    private TextField fee5Field;
    @FXML
    private TextField fee10Field;
    @FXML
    private TextField extraField;
    @FXML
    private TextField upliftField;
    @FXML
    private Label monthError;
    @FXML
    private Label priceError;
    @FXML
    private Label fee5Error;
    @FXML
    private Label fee10Error;
    @FXML
    private Label extraError;
    @FXML
    private Label upliftError;
    @FXML
    private Label messageLabel;
    @FXML
    private Button saveButton;

    private FormErrors errors;
    private TariffResponse editing;

    /**
     * Called by the FXMLLoader after the @FXML fields are injected: registers the error labels of the
     * form, sets up the table columns, makes a selected row fill the form, empties the form and loads
     * the tariffs.
     */
    @FXML
    private void initialize() {
        errors = new FormErrors(messageLabel)
                .field("billingMonth", monthError).field("pricePerKwh", priceError)
                .field("fee5a", fee5Error).field("fee10a", fee10Error)
                .field("feePerExtra5a", extraError).field("ruralUpliftPct", upliftError);
        Columns.text(monthColumn, tariff -> Format.month(tariff.billingMonth()));
        Columns.figure(priceColumn, TariffResponse::pricePerKwh, Format::number);
        Columns.figure(fee5Column, TariffResponse::fee5a, Format::number);
        Columns.figure(fee10Column, TariffResponse::fee10a, Format::number);
        Columns.figure(extraColumn, TariffResponse::feePerExtra5a, Format::number);
        Columns.figure(upliftColumn, TariffResponse::ruralUpliftPct, BigDecimal::toPlainString);
        Columns.text(lockedColumn, tariff -> tariff.locked() ? "Invoiced, locked" : "Editable");
        tariffTable.getSelectionModel().selectedItemProperty().addListener((obs, old, tariff) -> edit(tariff));
        handleNew();
        load();
    }

    /** Loads the tariffs in the background and fills the table. Called at the start and after a save. */
    private void load() {
        Tasks.run(tariffService::list, list -> tariffTable.getItems().setAll(list), errors);
    }

    /**
     * Called when the selection of the table changes: puts the tariff in the form. A locked tariff
     * (already invoiced) is shown read-only, with the form and the save button disabled.
     *
     * @param t the selected tariff, or null when the selection is lost (the form is then left as it is)
     */
    private void edit(TariffResponse t) {
        if (t == null) {
            return;
        }
        errors.clear();
        editing = t;
        formTitle.setText(t.locked() ? "Tariff of " + Format.month(t.billingMonth()) + " (locked)" : "Edit tariff");
        monthBox.setValue(t.billingMonth());
        priceField.setText(t.pricePerKwh().toPlainString());
        fee5Field.setText(t.fee5a().toPlainString());
        fee10Field.setText(t.fee10a().toPlainString());
        extraField.setText(t.feePerExtra5a().toPlainString());
        upliftField.setText(t.ruralUpliftPct().toPlainString());
        form.setDisable(t.locked());
        saveButton.setDisable(t.locked());
        if (t.locked()) {
            messageLabel.setText("Invoices were issued with this tariff, so it is read-only.");
        }
    }

    /**
     * New button: clears the selection and empties the form for a new tariff, with a rural uplift of
     * 10 %. Also called after a save.
     */
    @FXML
    private void handleNew() {
        editing = null;
        tariffTable.getSelectionModel().clearSelection();
        formTitle.setText("New tariff");
        for (TextField f : new TextField[]{priceField, fee5Field, fee10Field, extraField}) {
            f.clear();
        }
        upliftField.setText("10");
        form.setDisable(false);
        saveButton.setDisable(false);
        errors.clear();
    }

    /**
     * "Save tariff" button: validates the month and the five numbers, then creates or updates the
     * tariff in the background. On success the form is emptied, the list is reloaded and a
     * confirmation dialog is shown.
     */
    @FXML
    private void handleSave() {
        FormValidator check = new FormValidator();
        check.chosen("billingMonth", monthBox.getValue(), "Choose the month");
        TariffRequest request = new TariffRequest(monthBox.getValue(),
                check.positiveAmount("pricePerKwh", priceField.getText()),
                check.positiveAmount("fee5a", fee5Field.getText()),
                check.positiveAmount("fee10a", fee10Field.getText()),
                check.positiveAmount("feePerExtra5a", extraField.getText()),
                check.number("ruralUpliftPct", upliftField.getText(), BigDecimal.ZERO, true, HUNDRED, 1));
        if (!check.showOn(errors)) {
            return;
        }
        Integer id = editing == null ? null : editing.id();
        Tasks.run(() -> tariffService.save(id, request), saved -> {
            handleNew();
            load();
            Dialogs.info("Tariff saved", "The tariff of " + Format.month(saved.billingMonth()) + " is saved.");
        }, errors, saveButton);
    }
}
