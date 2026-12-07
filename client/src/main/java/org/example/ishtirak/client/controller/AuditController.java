package org.example.ishtirak.client.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import org.example.ishtirak.client.component.Columns;
import org.example.ishtirak.client.concurrent.Tasks;
import org.example.ishtirak.client.service.AuditService;
import org.example.ishtirak.client.service.Services;
import org.example.ishtirak.client.util.Format;
import org.example.ishtirak.common.audit.AuditEventResponse;
import org.example.ishtirak.common.dto.PageResponse;

/**
 * Audit log (admin): who recorded which payment, voided which invoice or ran the billing, newest
 * first. The lines are the domain events that the server's Kafka consumer stored. Uses AuditService.
 */
public class AuditController {
    @FXML
    private ComboBox<String> typeFilter;
    @FXML
    private Button refreshButton;
    @FXML
    private TableView<AuditEventResponse> auditTable;
    @FXML
    private TableColumn<AuditEventResponse, String> whenColumn;
    @FXML
    private TableColumn<AuditEventResponse, String> eventColumn;
    @FXML
    private TableColumn<AuditEventResponse, String> userColumn;
    @FXML
    private TableColumn<AuditEventResponse, String> detailsColumn;
    @FXML
    private Button previousButton;
    @FXML
    private Button nextButton;
    @FXML
    private Label pageLabel;

    private final AuditService auditService = Services.audit();

    private int page;
    private int totalPages = 1;

    /**
     * Called by the FXMLLoader after the @FXML fields are injected: sets up the columns and the
     * filter, then loads the first page. Choosing another filter reloads from the first page.
     */
    @FXML
    private void initialize() {
        Columns.text(whenColumn, event -> Format.dateTime(event.occurredAt()));
        Columns.text(eventColumn, event -> AuditService.typeLabel(event.type()));
        Columns.text(userColumn, AuditEventResponse::actor);
        Columns.text(detailsColumn, AuditService::describe);
        typeFilter.getItems().setAll(AuditService.filters());
        typeFilter.setValue(AuditService.ALL_EVENTS);
        typeFilter.valueProperty().addListener((obs, old, filter) -> handleRefresh());
        handleRefresh();
    }

    /** Refresh button, or a change of the filter: shows the newest events again from the first page. */
    @FXML
    private void handleRefresh() {
        page = 0;
        load();
    }

    /** Previous button: shows the page of newer events. */
    @FXML
    private void handlePrevious() {
        if (page > 0) {
            page--;
            load();
        }
    }

    /** Next button: shows the page of older events. */
    @FXML
    private void handleNext() {
        if (page + 1 < totalPages) {
            page++;
            load();
        }
    }

    /** Loads the current page in the background; the buttons are disabled while it runs. */
    private void load() {
        String filter = typeFilter.getValue();
        int requested = page;
        // show() decides afterwards whether Previous/Next stay enabled
        Tasks.run(() -> auditService.list(filter, requested), this::show, null,
                refreshButton, previousButton, nextButton);
    }

    /**
     * Shows a page of the audit trail and its position.
     *
     * @param result the page returned by the server
     */
    private void show(PageResponse<AuditEventResponse> result) {
        auditTable.getItems().setAll(result.content());
        totalPages = Math.max(1, result.totalPages());
        pageLabel.setText("Page " + (result.page() + 1) + " of " + totalPages + ", " + result.totalElements() + " events");
        previousButton.setDisable(result.page() == 0);
        nextButton.setDisable(result.page() + 1 >= totalPages);
    }
}
