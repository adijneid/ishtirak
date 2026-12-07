package org.example.ishtirak.client.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import org.example.ishtirak.client.component.Columns;
import org.example.ishtirak.client.component.Dialogs;
import org.example.ishtirak.client.component.FormErrors;
import org.example.ishtirak.client.component.FormValidator;
import org.example.ishtirak.client.component.ReasonDialog;
import org.example.ishtirak.client.concurrent.Tasks;
import org.example.ishtirak.client.navigation.SceneManager;
import org.example.ishtirak.client.navigation.View;
import org.example.ishtirak.client.service.InvoiceService;
import org.example.ishtirak.client.service.Services;
import org.example.ishtirak.client.service.SubscriberService;
import org.example.ishtirak.client.service.SubscriptionService;
import org.example.ishtirak.client.util.Format;
import org.example.ishtirak.client.util.Printing;
import org.example.ishtirak.common.invoice.InvoiceResponse;
import org.example.ishtirak.common.invoice.InvoiceStatus;
import org.example.ishtirak.common.payment.PaymentHistoryItem;
import org.example.ishtirak.common.subscriber.SubscriberDetailResponse;
import org.example.ishtirak.common.subscriber.SubscriberResponse;
import org.example.ishtirak.common.subscriber.SubscriberStatus;
import org.example.ishtirak.common.subscription.SubscriptionRequest;
import org.example.ishtirak.common.subscription.SubscriptionResponse;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

/**
 * V4 Subscriber Details: profile, subscriptions (add meter, change amperage, end), invoices and payments.
 * Uses SubscriberService for the profile, SubscriptionService for the meters and InvoiceService for the
 * invoices and their payment history.
 */
public class SubscriberDetailsController {
    private final SubscriberService subscriberService = Services.subscribers();
    private final SubscriptionService subscriptionService = Services.subscriptions();
    private final InvoiceService invoiceService = Services.invoices();

    @FXML
    private Label titleLabel;
    @FXML
    private Label phoneLabel;
    @FXML
    private Label addressLabel;
    @FXML
    private Label zoneLabel;
    @FXML
    private Label statusLabel;
    @FXML
    private Label createdLabel;
    @FXML
    private Label balanceLabel;

    @FXML
    private TableView<SubscriptionResponse> subscriptionTable;
    @FXML
    private TableColumn<SubscriptionResponse, String> meterColumn;
    @FXML
    private TableColumn<SubscriptionResponse, String> ampColumn;
    @FXML
    private TableColumn<SubscriptionResponse, String> initialColumn;
    @FXML
    private TableColumn<SubscriptionResponse, String> startColumn;
    @FXML
    private TableColumn<SubscriptionResponse, String> endColumn;
    @FXML
    private TableColumn<SubscriptionResponse, String> activeColumn;
    @FXML
    private Label subscriptionFormTitle;
    @FXML
    private TextField meterField;
    @FXML
    private ComboBox<Integer> amperageBox;
    @FXML
    private TextField initialField;
    @FXML
    private DatePicker startPicker;
    @FXML
    private DatePicker endPicker;
    @FXML
    private Label meterError;
    @FXML
    private Label amperageError;
    @FXML
    private Label initialError;
    @FXML
    private Label startError;
    @FXML
    private Label endError;
    @FXML
    private Label subscriptionMessage;
    @FXML
    private Button addMeterButton;
    @FXML
    private Button saveMeterButton;
    @FXML
    private Button endButton;

    @FXML
    private TableView<InvoiceResponse> invoiceTable;
    @FXML
    private TableColumn<InvoiceResponse, String> invMonthColumn;
    @FXML
    private TableColumn<InvoiceResponse, String> invMeterColumn;
    @FXML
    private TableColumn<InvoiceResponse, BigDecimal> invKwhColumn;
    @FXML
    private TableColumn<InvoiceResponse, BigDecimal> invAmountColumn;
    @FXML
    private TableColumn<InvoiceResponse, BigDecimal> invPaidColumn;
    @FXML
    private TableColumn<InvoiceResponse, BigDecimal> invBalanceColumn;
    @FXML
    private TableColumn<InvoiceResponse, String> invStatusColumn;
    @FXML
    private Button voidButton;
    @FXML
    private Button printInvoiceButton;
    @FXML
    private Button whatsAppButton;
    @FXML
    private TableView<PaymentHistoryItem> paymentTable;
    @FXML
    private TableColumn<PaymentHistoryItem, String> payReceiptColumn;
    @FXML
    private TableColumn<PaymentHistoryItem, BigDecimal> payAmountColumn;
    @FXML
    private TableColumn<PaymentHistoryItem, String> payMethodColumn;
    @FXML
    private TableColumn<PaymentHistoryItem, String> payDateColumn;
    @FXML
    private TableColumn<PaymentHistoryItem, String> payByColumn;

    private FormErrors subscriptionErrors;
    private int subscriberId;
    private SubscriptionResponse selectedSubscription;
    private boolean subscriberClosed;

    /**
     * Called by the FXMLLoader after the @FXML fields are injected: registers the error labels of the
     * meter form, fills the amperage box, sets up the columns of the three tables, makes a selected
     * subscription fill the form and a selected invoice load its payments, disables the invoice
     * buttons and empties the meter form. The data itself is loaded later, by {@link #load(int)}.
     */
    @FXML
    private void initialize() {
        subscriptionErrors = new FormErrors(subscriptionMessage)
                .field("meterSerial", meterError).field("amperage", amperageError)
                .field("initialReading", initialError).field("startDate", startError)
                .field("endDate", endError);
        amperageBox.getItems().setAll(SubscriptionService.amperages());
        Columns.text(meterColumn, SubscriptionResponse::meterSerial);
        Columns.text(ampColumn, s -> s.amperage() + " A");
        Columns.text(initialColumn, s -> Format.kwh(s.initialReading()));
        Columns.text(startColumn, SubscriptionResponse::startDate);
        Columns.text(endColumn, s -> s.endDate() == null ? "" : s.endDate());
        Columns.text(activeColumn, s -> s.active() ? "Active" : "Ended");
        subscriptionTable.getSelectionModel().selectedItemProperty().addListener((obs, old, s) -> editSubscription(s));

        Columns.text(invMonthColumn, invoice -> Format.month(invoice.month()));
        Columns.text(invMeterColumn, InvoiceResponse::meterSerial);
        Columns.figure(invKwhColumn, InvoiceResponse::kwh, Format::kwh);
        Columns.figure(invAmountColumn, InvoiceResponse::amountDue, Format::number);
        Columns.figure(invPaidColumn, InvoiceResponse::paid, Format::number);
        Columns.figure(invBalanceColumn, InvoiceResponse::balance, Format::number);
        Columns.text(invStatusColumn, invoice -> Format.label(invoice.status()));
        invoiceTable.getSelectionModel().selectedItemProperty().addListener((obs, old, invoice) -> showPayments(invoice));

        Columns.text(payReceiptColumn, PaymentHistoryItem::receiptNo);
        Columns.figure(payAmountColumn, PaymentHistoryItem::amount, Format::lbp);
        Columns.text(payMethodColumn, payment -> Format.label(payment.method()));
        Columns.text(payDateColumn, payment -> Format.dateTime(payment.paidAt()));
        Columns.text(payByColumn, PaymentHistoryItem::receivedBy);
        voidButton.setDisable(true);
        printInvoiceButton.setDisable(true);
        whatsAppButton.setDisable(true);
        clearSubscriptionForm();
    }

    /**
     * Shows a subscriber; called by the screen that opens this view, and again after every change made
     * here. Loads the profile with its subscriptions and the invoices in two background calls.
     *
     * @param id the subscriber to display
     */
    public void load(int id) {
        subscriberId = id;
        Tasks.run(() -> subscriberService.get(id), this::show, null);
        Tasks.run(() -> invoiceService.ofSubscriber(id), invoices -> {
            invoiceTable.getItems().setAll(invoices);
            paymentTable.getItems().clear();
        }, null);
    }

    /**
     * Success callback of the profile load: fills the profile labels and the subscription table.
     * "Add meter" is disabled for a closed subscriber.
     *
     * @param detail the subscriber with the balance and the subscriptions
     */
    private void show(SubscriberDetailResponse detail) {
        SubscriberResponse s = detail.subscriber();
        titleLabel.setText(s.fullName());
        phoneLabel.setText(s.phone());
        addressLabel.setText(s.address() == null ? "-" : s.address());
        zoneLabel.setText(s.zoneName());
        statusLabel.setText(SubscriberService.statusName(s.status()));
        createdLabel.setText(Format.dateTime(s.createdAt()));
        balanceLabel.setText(Format.lbp(s.balance()));
        subscriptionTable.getItems().setAll(detail.subscriptions());
        subscriberClosed = s.status() == SubscriberStatus.CLOSED;
        addMeterButton.setDisable(subscriberClosed || selectedSubscription != null);
    }

    // ---------------- subscriptions ----------------

    /**
     * Called when the selection of the subscription table changes: puts the meter in the form, enables
     * "Save changes" and disables "Add meter"; "End subscription" is enabled only for an active meter.
     *
     * @param s the selected subscription, or null when the selection is lost (the form is then emptied)
     */
    private void editSubscription(SubscriptionResponse s) {
        if (s == null) {
            // selection lost (e.g. the table reloaded): reset to an empty "new meter" form
            if (selectedSubscription != null) {
                clearSubscriptionForm();
            }
            return;
        }
        selectedSubscription = s;
        subscriptionErrors.clear();
        subscriptionFormTitle.setText("Meter " + s.meterSerial());
        meterField.setText(s.meterSerial());
        amperageBox.setValue(s.amperage());
        initialField.setText(s.initialReading().toPlainString());
        startPicker.setValue(s.startDate());
        endPicker.setValue(s.endDate() != null ? s.endDate() : LocalDate.now());
        saveMeterButton.setDisable(false);
        // the form now holds an existing meter: adding it again would only give DUPLICATE_METER (click New first)
        addMeterButton.setDisable(true);
        // a meter that has already ended cannot be ended again
        endButton.setDisable(!s.active());
    }

    /**
     * New button of the meter form: clears the selection and empties the form for a new meter (5 A,
     * initial reading 0, starting on the first day of this month). Also called after every change.
     */
    @FXML
    private void clearSubscriptionForm() {
        selectedSubscription = null;
        subscriptionTable.getSelectionModel().clearSelection();
        subscriptionFormTitle.setText("New meter");
        meterField.clear();
        amperageBox.setValue(5);
        initialField.setText("0");
        startPicker.setValue(LocalDate.now().withDayOfMonth(1));
        endPicker.setValue(LocalDate.now());
        saveMeterButton.setDisable(true);
        endButton.setDisable(true);
        addMeterButton.setDisable(subscriberClosed);
        subscriptionErrors.clear();
    }

    /**
     * Validates the meter form on the client and builds the request from it. Used by "Add meter" and
     * "Save changes".
     *
     * @return the request to send, or null after showing what is wrong under the inputs
     */
    private SubscriptionRequest subscriptionRequest() {
        FormValidator check = new FormValidator();
        check.required("meterSerial", meterField.getText(), "Type the serial number of the meter");
        check.maxLength("meterSerial", meterField.getText(), 30);
        check.chosen("amperage", amperageBox.getValue(), "Choose the amperage");
        BigDecimal initial = check.number("initialReading", initialField.getText(), BigDecimal.ZERO, true, null, 1);
        check.chosen("startDate", startPicker.getValue(), "Choose the start date");
        if (!check.showOn(subscriptionErrors)) {
            return null;
        }
        return new SubscriptionRequest(subscriberId, meterField.getText(), amperageBox.getValue(),
                initial, startPicker.getValue());
    }

    /**
     * "Add meter" button: validates the meter form, then creates the subscription in the background.
     * On success the form is emptied and the subscriber is reloaded.
     */
    @FXML
    private void handleAddMeter() {
        SubscriptionRequest request = subscriptionRequest();
        if (request == null) {
            return;
        }
        Tasks.run(() -> subscriptionService.create(request), saved -> {
            clearSubscriptionForm();
            load(subscriberId);
        }, subscriptionErrors, addMeterButton);
    }

    /**
     * "Save changes" button: validates the meter form, then updates the selected subscription in the
     * background. On success the form is emptied, the subscriber is reloaded and a dialog explains
     * when the change applies. Amperage change: issued invoices keep their amounts, the new value
     * applies to the next billing run. Does nothing if no subscription is selected.
     */
    @FXML
    private void handleSaveMeter() {
        SubscriptionResponse target = selectedSubscription;
        if (target == null) {
            return;
        }
        SubscriptionRequest request = subscriptionRequest();
        if (request == null) {
            return;
        }
        Tasks.run(() -> subscriptionService.update(target.id(), request), saved -> {
            clearSubscriptionForm();
            load(subscriberId);
            Dialogs.info("Meter saved", "Changes apply from the next month that is not yet invoiced.");
        }, subscriptionErrors, saveMeterButton);
    }

    /**
     * "End subscription" button: checks that an end date is chosen and is not before the start date,
     * asks for a confirmation, then ends the selected subscription in the background. On success the
     * form is emptied and the subscriber is reloaded. Does nothing if no subscription is selected.
     */
    @FXML
    private void handleEndSubscription() {
        SubscriptionResponse target = selectedSubscription;
        if (target == null) {
            return;
        }
        LocalDate endDate = endPicker.getValue();
        FormValidator check = new FormValidator();
        check.chosen("endDate", endDate, "Choose the last day of the subscription");
        if (endDate != null && endDate.isBefore(target.startDate())) {
            check.reject("endDate", "Must be on or after the start date");
        }
        if (!check.showOn(subscriptionErrors) || !Dialogs.confirm("End subscription",
                "End meter " + target.meterSerial() + " on " + endDate + "?", "End subscription")) {
            return;
        }
        Tasks.run(() -> subscriptionService.end(target.id(), endDate), saved -> {
            clearSubscriptionForm();
            load(subscriberId);
        }, subscriptionErrors, endButton);
    }

    // ---------------- invoices ----------------

    /**
     * Called when the selection of the invoice table changes: empties the payment table, enables the
     * void and print buttons as the invoice allows (a void invoice cannot be voided again), then loads
     * the payments of the invoice in the background.
     *
     * @param invoice the selected invoice, or null when the selection is lost
     */
    private void showPayments(InvoiceResponse invoice) {
        paymentTable.getItems().clear();
        voidButton.setDisable(invoice == null || invoice.status() == InvoiceStatus.VOID);
        printInvoiceButton.setDisable(invoice == null);
        // a void bill is not owed, so there is nothing to send
        whatsAppButton.setDisable(invoice == null || invoice.status() == InvoiceStatus.VOID);
        if (invoice == null) {
            return;
        }
        Tasks.run(() -> invoiceService.payments(invoice.id()), payments -> paymentTable.getItems().setAll(payments), null);
    }

    /**
     * "Void invoice" button: asks for the reason in a dialog, then voids the selected invoice in the
     * background and reloads the subscriber. Does nothing if no invoice is selected or the dialog is
     * cancelled. An invoice with payments is refused by the server and the reason is shown.
     */
    @FXML
    private void handleVoid() {
        InvoiceResponse invoice = invoiceTable.getSelectionModel().getSelectedItem();
        if (invoice == null) {
            return;
        }
        Optional<String> reason = new ReasonDialog("Void invoice",
                "Void the invoice of " + Format.month(invoice.month()) + " (" + Format.lbp(invoice.amountDue()) + ")?",
                "Void invoice", InvoiceService.MAX_REASON_LENGTH).showAndWait();
        if (reason.isEmpty()) {
            return;
        }
        Tasks.run(() -> invoiceService.voidInvoice(invoice.id(), reason.get()), voided -> load(subscriberId), null, voidButton);
    }

    /**
     * "Print invoice" button: prints the selected invoice (a copy for the subscriber, e.g. when a bill
     * is disputed). Does nothing if no invoice is selected.
     */
    @FXML
    private void handlePrintInvoice() {
        InvoiceResponse invoice = invoiceTable.getSelectionModel().getSelectedItem();
        if (invoice == null) {
            return;
        }
        Printing.print("Ishtirak invoice " + invoice.id(), Printing.document("Invoice",
                "Generator subscription, " + Format.month(invoice.month()), Printing.invoiceLines(invoice, phoneLabel.getText())));
    }

    /**
     * "Send by WhatsApp" button: opens WhatsApp with a chat to the subscriber's phone and the selected
     * bill already typed. Nothing is sent until the user presses Send in WhatsApp.
     */
    @FXML
    private void handleWhatsApp() {
        InvoiceResponse invoice = invoiceTable.getSelectionModel().getSelectedItem();
        if (invoice == null) {
            return;
        }
        try {
            SceneManager.openLink(InvoiceService.whatsAppLink(invoice, phoneLabel.getText()));
        } catch (IllegalArgumentException e) {
            Dialogs.warn("No WhatsApp number", "The phone number of this subscriber (" + phoneLabel.getText()
                    + ") cannot be used for WhatsApp. Correct it on the Subscribers screen.");
        }
    }

    /** "Back to subscribers" button: returns to the list of subscribers. */
    @FXML
    private void handleBack() {
        SceneManager.showView(View.SUBSCRIBERS);
    }
}
