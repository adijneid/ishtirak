package org.example.ishtirak.client.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import org.example.ishtirak.client.component.Columns;
import org.example.ishtirak.client.component.Dialogs;
import org.example.ishtirak.client.component.FormErrors;
import org.example.ishtirak.client.component.FormValidator;
import org.example.ishtirak.client.component.ZoneComboBox;
import org.example.ishtirak.client.concurrent.Tasks;
import org.example.ishtirak.client.navigation.SceneManager;
import org.example.ishtirak.client.navigation.View;
import org.example.ishtirak.client.service.Services;
import org.example.ishtirak.client.service.SubscriberService;
import org.example.ishtirak.client.service.ZoneService;
import org.example.ishtirak.client.session.SessionContext;
import org.example.ishtirak.client.util.Format;
import org.example.ishtirak.common.dto.PageResponse;
import org.example.ishtirak.common.subscriber.SubscriberRequest;
import org.example.ishtirak.common.subscriber.SubscriberResponse;
import org.example.ishtirak.common.subscriber.SubscriberStatus;

import java.math.BigDecimal;

/**
 * V3 Subscribers: searchable list; add, edit or close (admin). Collectors only read.
 * Uses ZoneService for the zone boxes and SubscriberService for the list and for every change.
 */
public class SubscribersController {
    private final ZoneService zoneService = Services.zones();
    private final SubscriberService subscriberService = Services.subscribers();

    @FXML
    private TextField searchField;
    @FXML
    private ZoneComboBox zoneFilter;
    @FXML
    private ComboBox<String> statusFilter;
    @FXML
    private Button searchButton;
    @FXML
    private TableView<SubscriberResponse> subscriberTable;
    @FXML
    private TableColumn<SubscriberResponse, String> nameColumn;
    @FXML
    private TableColumn<SubscriberResponse, String> phoneColumn;
    @FXML
    private TableColumn<SubscriberResponse, String> zoneColumn;
    @FXML
    private TableColumn<SubscriberResponse, String> statusColumn;
    @FXML
    private TableColumn<SubscriberResponse, BigDecimal> balanceColumn;
    @FXML
    private Label pageLabel;
    @FXML
    private Button previousButton;
    @FXML
    private Button nextButton;

    @FXML
    private VBox formPanel;
    @FXML
    private Label formTitle;
    @FXML
    private TextField nameField;
    @FXML
    private TextField phoneField;
    @FXML
    private TextField addressField;
    @FXML
    private ZoneComboBox zoneField;
    @FXML
    private Label nameError;
    @FXML
    private Label phoneError;
    @FXML
    private Label addressError;
    @FXML
    private Label zoneError;
    @FXML
    private Label messageLabel;
    @FXML
    private Button saveButton;
    @FXML
    private Button closeButton;
    @FXML
    private Button detailsButton;

    private FormErrors errors;
    private SubscriberResponse editing;
    private int page;
    private int totalPages;

    /**
     * Called by the FXMLLoader after the @FXML fields are injected: registers the error labels of the
     * form, sets up the table columns and the status filter, hides the form for a collector, makes a
     * selected row fill the form and a double click open the details (administrator only), loads the
     * zones in the background, empties the form and runs the first search.
     */
    @FXML
    private void initialize() {
        errors = new FormErrors(messageLabel)
                .field("fullName", nameError).field("phone", phoneError)
                .field("address", addressError).field("zoneId", zoneError);
        Columns.text(nameColumn, SubscriberResponse::fullName);
        Columns.text(phoneColumn, SubscriberResponse::phone);
        Columns.text(zoneColumn, SubscriberResponse::zoneName);
        Columns.text(statusColumn, s -> SubscriberService.statusName(s.status()));
        Columns.figure(balanceColumn, SubscriberResponse::balance, Format::lbp);

        statusFilter.getItems().setAll(SubscriberService.STATUS_FILTERS);
        statusFilter.setValue(SubscriberService.STATUS_FILTERS.get(0));

        // collectors: read-only list (proposal V3), no details view (V4 is admin only)
        boolean admin = SessionContext.isAdmin();
        formPanel.setVisible(admin);
        formPanel.setManaged(admin);

        subscriberTable.getSelectionModel().selectedItemProperty().addListener((obs, old, s) -> edit(s));
        subscriberTable.setRowFactory(table -> {
            TableRow<SubscriberResponse> row = new TableRow<>();
            row.setOnMouseClicked(event -> {
                if (admin && event.getClickCount() == 2 && !row.isEmpty()) {
                    showDetails(row.getItem().id());
                }
            });
            return row;
        });

        Tasks.run(zoneService::list, zones -> {
            zoneFilter.setZones(zones);
            zoneField.setZones(zones);
            zoneField.setValue(null);
        }, null);
        handleNew();
        handleSearch();
    }

    /** Search button, or Enter in the search field: goes back to the first page and loads it. */
    @FXML
    private void handleSearch() {
        page = 0;
        load();
    }

    /**
     * Loads the current page of the list in the background, with the filters and the search text of
     * the screen.
     */
    private void load() {
        Integer zoneId = zoneFilter.getZoneId();
        String status = statusFilter.getValue();
        String search = searchField.getText();
        int requested = page;
        // show() decides afterwards whether Previous/Next stay enabled
        Tasks.run(() -> subscriberService.search(zoneId, status, search, requested),
                this::show, null, searchButton, previousButton, nextButton);
    }

    /**
     * Success callback of the load: fills the table and the page line, and enables Previous and Next
     * only when there is a page to go to.
     *
     * @param result the page received from the server
     */
    private void show(PageResponse<SubscriberResponse> result) {
        subscriberTable.getItems().setAll(result.content());
        totalPages = Math.max(1, result.totalPages());
        pageLabel.setText("Page " + (result.page() + 1) + " of " + totalPages + ", " + result.totalElements() + " subscribers");
        previousButton.setDisable(result.page() == 0);
        nextButton.setDisable(result.page() + 1 >= totalPages);
    }

    /** Previous button: loads the page before the current one, if there is one. */
    @FXML
    private void handlePrevious() {
        if (page > 0) {
            page--;
            load();
        }
    }

    /** Next button: loads the page after the current one, if there is one. */
    @FXML
    private void handleNext() {
        if (page + 1 < totalPages) {
            page++;
            load();
        }
    }

    /**
     * Called when the selection of the table changes: puts the subscriber in the form and enables
     * "Open details"; "Close subscriber" stays disabled for a subscriber who is already closed.
     *
     * @param s the selected subscriber, or null when the selection is lost (the form is then left as it is)
     */
    private void edit(SubscriberResponse s) {
        if (s == null) {
            return;
        }
        errors.clear();
        editing = s;
        formTitle.setText("Edit subscriber");
        nameField.setText(s.fullName());
        phoneField.setText(s.phone());
        addressField.setText(s.address() == null ? "" : s.address());
        zoneField.selectZone(s.zoneId());
        closeButton.setDisable(s.status() == SubscriberStatus.CLOSED);
        detailsButton.setDisable(false);
    }

    /**
     * New button: clears the selection and empties the form for a new subscriber. Also called after a
     * save or a close.
     */
    @FXML
    private void handleNew() {
        editing = null;
        subscriberTable.getSelectionModel().clearSelection();
        formTitle.setText("New subscriber");
        nameField.clear();
        phoneField.clear();
        addressField.clear();
        zoneField.setValue(null);
        closeButton.setDisable(true);
        detailsButton.setDisable(true);
        errors.clear();
    }

    /**
     * "Save subscriber" button: validates the form, then creates or updates the subscriber in the
     * background. On success the form is emptied, the page is reloaded and a confirmation dialog is
     * shown.
     */
    @FXML
    private void handleSave() {
        SubscriberRequest request = new SubscriberRequest(nameField.getText(), phoneField.getText(),
                addressField.getText(), zoneField.getZoneId());
        FormValidator check = new FormValidator();
        check.required("fullName", request.fullName(), "Type the name of the subscriber");
        check.maxLength("fullName", request.fullName(), 80);
        check.phone("phone", request.phone());
        check.maxLength("address", request.address(), 150);
        check.chosen("zoneId", request.zoneId(), "Choose a zone");
        if (!check.showOn(errors)) {
            return;
        }
        Integer id = editing == null ? null : editing.id();
        Tasks.run(() -> subscriberService.save(id, request), saved -> {
            handleNew();
            load();
            Dialogs.info("Subscriber saved", saved.fullName() + " is saved.");
        }, errors, saveButton);
    }

    /**
     * "Close subscriber" button: asks for a confirmation, then closes the subscriber of the form in
     * the background. On success the form is emptied and the page is reloaded. A subscriber with an
     * active meter or an unpaid balance is refused by the server and the reason is shown.
     */
    @FXML
    private void handleClose() {
        SubscriberResponse target = editing;
        if (target == null || !Dialogs.confirm("Close subscriber",
                "Close " + target.fullName() + "? A closed subscriber cannot get new meters.", "Close subscriber")) {
            return;
        }
        Tasks.run(() -> subscriberService.close(target.id()), closed -> {
            handleNew();
            load();
        }, errors, closeButton);
    }

    /** "Open details" button: opens the details view of the subscriber of the form. */
    @FXML
    private void handleDetails() {
        if (editing != null) {
            showDetails(editing.id());
        }
    }

    /**
     * Navigates to the Subscriber Details view and tells its controller which subscriber to load.
     * Called by the "Open details" button and by a double click on a row.
     *
     * @param subscriberId id of the subscriber to show
     */
    private void showDetails(int subscriberId) {
        SceneManager.<SubscriberDetailsController>showView(View.SUBSCRIBER_DETAILS).load(subscriberId);
    }
}
