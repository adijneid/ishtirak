package org.example.ishtirak.client.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import org.example.ishtirak.client.component.Columns;
import org.example.ishtirak.client.component.FormErrors;
import org.example.ishtirak.client.component.FormValidator;
import org.example.ishtirak.client.concurrent.Tasks;
import org.example.ishtirak.client.service.InvoiceService;
import org.example.ishtirak.client.service.PaymentService;
import org.example.ishtirak.client.service.Services;
import org.example.ishtirak.client.service.SubscriberService;
import org.example.ishtirak.client.util.Format;
import org.example.ishtirak.client.util.Printing;
import org.example.ishtirak.common.invoice.InvoiceResponse;
import org.example.ishtirak.common.subscriber.SubscriberResponse;

import java.math.BigDecimal;
import java.util.List;

/**
 * V8 Payment counter: find a subscriber, pick an open invoice, record a full or partial payment.
 * Uses SubscriberService for the search, InvoiceService for the open invoices and PaymentService to
 * record the payment.
 */
public class PaymentCounterController {
    private final SubscriberService subscriberService = Services.subscribers();
    private final InvoiceService invoiceService = Services.invoices();
    private final PaymentService paymentService = Services.payments();

    @FXML
    private TextField searchField;
    @FXML
    private Button searchButton;
    @FXML
    private TableView<SubscriberResponse> subscriberTable;
    @FXML
    private TableColumn<SubscriberResponse, String> nameColumn;
    @FXML
    private TableColumn<SubscriberResponse, String> phoneColumn;
    @FXML
    private TableColumn<SubscriberResponse, BigDecimal> balanceColumn;
    @FXML
    private TableView<InvoiceResponse> invoiceTable;
    @FXML
    private TableColumn<InvoiceResponse, String> monthColumn;
    @FXML
    private TableColumn<InvoiceResponse, String> meterColumn;
    @FXML
    private TableColumn<InvoiceResponse, BigDecimal> dueColumn;
    @FXML
    private TableColumn<InvoiceResponse, BigDecimal> openColumn;
    @FXML
    private TableColumn<InvoiceResponse, String> statusColumn;
    @FXML
    private TextField amountField;
    @FXML
    private ComboBox<String> methodBox;
    @FXML
    private Label amountError;
    @FXML
    private Label methodError;
    @FXML
    private Label messageLabel;
    @FXML
    private Label receiptLabel;
    @FXML
    private Button payButton;
    @FXML
    private Button printReceiptButton;

    private FormErrors errors;
    /** Lines of the last receipt, printed by "Print receipt"; null until a payment is recorded. */
    private List<Printing.Line> lastReceipt;

    /**
     * Called by the FXMLLoader after the @FXML fields are injected: registers the error labels of the
     * payment form, sets up the columns of both tables, fills the method box, disables the pay and
     * print buttons, and adds the selection listeners. Selecting a subscriber loads the open invoices;
     * selecting an invoice proposes its balance as the amount.
     */
    @FXML
    private void initialize() {
        errors = new FormErrors(messageLabel).field("amount", amountError).field("method", methodError);
        Columns.text(nameColumn, SubscriberResponse::fullName);
        Columns.text(phoneColumn, SubscriberResponse::phone);
        Columns.figure(balanceColumn, SubscriberResponse::balance, Format::lbp);
        Columns.text(monthColumn, invoice -> Format.month(invoice.month()));
        Columns.text(meterColumn, InvoiceResponse::meterSerial);
        Columns.figure(dueColumn, InvoiceResponse::amountDue, Format::number);
        Columns.figure(openColumn, InvoiceResponse::balance, Format::number);
        Columns.text(statusColumn, invoice -> Format.label(invoice.status()));
        methodBox.getItems().setAll(PaymentService.methods());
        methodBox.setValue(methodBox.getItems().get(0));
        payButton.setDisable(true);
        printReceiptButton.setDisable(true);
        subscriberTable.getSelectionModel().selectedItemProperty().addListener((obs, old, s) -> loadInvoices(s));
        invoiceTable.getSelectionModel().selectedItemProperty().addListener((obs, old, invoice) -> {
            payButton.setDisable(invoice == null);
            amountField.setText(invoice == null ? "" : invoice.balance().toPlainString());
            errors.clear();
        });
    }

    /**
     * Find button, or Enter in the search field: searches the active subscribers in the background
     * and empties the invoice table.
     */
    @FXML
    private void handleSearch() {
        search(null);
    }

    /**
     * Runs the search in the background and fills the subscriber table. Afterwards selects the given
     * subscriber again, if still in the result.
     *
     * @param keepSelected the subscriber to select again, or null for no selection
     */
    private void search(SubscriberResponse keepSelected) {
        String search = searchField.getText();
        Tasks.run(() -> subscriberService.searchActive(search), found -> {
            subscriberTable.getItems().setAll(found);
            if (keepSelected == null) {
                invoiceTable.getItems().clear();
            } else {
                // selecting the subscriber reloads their open invoices through the selection listener
                found.stream().filter(s -> s.id().equals(keepSelected.id())).findFirst()
                        .ifPresent(s -> subscriberTable.getSelectionModel().select(s));
            }
        }, null, searchButton);
    }

    /**
     * Called when the selection of the subscriber table changes: empties the invoice table, then loads
     * the open invoices of the subscriber in the background.
     *
     * @param subscriber the selected subscriber, or null when the selection is lost
     */
    private void loadInvoices(SubscriberResponse subscriber) {
        invoiceTable.getItems().clear();
        if (subscriber == null) {
            return;
        }
        Tasks.run(() -> invoiceService.openOfSubscriber(subscriber.id()),
                invoices -> invoiceTable.getItems().setAll(invoices), null);
    }

    /**
     * "Record payment" button: validates the amount and the method, then records the payment on the
     * selected invoice in the background. On success the receipt is shown, printing is enabled and the
     * list is searched again to refresh the balances. Does nothing if no invoice is selected.
     */
    @FXML
    private void handlePay() {
        InvoiceResponse invoice = invoiceTable.getSelectionModel().getSelectedItem();
        if (invoice == null) {
            return;
        }
        String method = methodBox.getValue();
        FormValidator check = new FormValidator();
        BigDecimal amount = check.positiveAmount("amount", amountField.getText());
        check.chosen("method", method, "Choose how the subscriber pays");
        if (!check.showOn(errors)) {
            return;
        }
        SubscriberResponse subscriber = subscriberTable.getSelectionModel().getSelectedItem();
        Tasks.run(() -> paymentService.pay(invoice, amount, method), receipt -> {
            receiptLabel.setText(receipt.summary());
            lastReceipt = receipt.lines();
            printReceiptButton.setDisable(false);
            // refreshes the balances in the list without losing the selection
            search(subscriber);
        }, errors, payButton);
    }

    /**
     * "Print receipt" button: prints the receipt of the last payment recorded on this screen. Does
     * nothing if no payment was recorded yet.
     */
    @FXML
    private void handlePrintReceipt() {
        if (lastReceipt != null) {
            Printing.print("Ishtirak receipt", Printing.document("Payment receipt", null, lastReceipt));
        }
    }
}
