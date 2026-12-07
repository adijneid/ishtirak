package org.example.ishtirak.client.controller;

import javafx.fxml.FXML;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import org.example.ishtirak.client.component.Dialogs;
import org.example.ishtirak.client.model.AppStatus;
import org.example.ishtirak.client.navigation.SceneManager;
import org.example.ishtirak.client.navigation.View;
import org.example.ishtirak.client.service.Services;
import org.example.ishtirak.client.service.UserService;
import org.example.ishtirak.client.session.SessionContext;
import org.example.ishtirak.common.user.Role;

import java.util.List;

/**
 * Main window: side menu on the left, the selected view in the centre. It only reacts to the menu:
 * the views are loaded by SceneManager, and the loading indicator and the "server unreachable"
 * banner follow AppStatus through bindings. It calls no service except AuthService to log out.
 */
public class MainController {
    @FXML
    private VBox menu;
    @FXML
    private Button dashboardButton;
    @FXML
    private Button subscribersButton;
    @FXML
    private Button readingsButton;
    @FXML
    private Button tariffsButton;
    @FXML
    private Button billingButton;
    @FXML
    private Button paymentsButton;
    @FXML
    private Button arrearsButton;
    @FXML
    private Button zonesButton;
    @FXML
    private Button cashupButton;
    @FXML
    private Button usersButton;
    @FXML
    private Button auditButton;
    @FXML
    private Button passwordButton;
    @FXML
    private Label userLabel;
    @FXML
    private StackPane content;
    @FXML
    private HBox connectionBanner;
    @FXML
    private ProgressIndicator busyIndicator;

    /**
     * Called by the FXMLLoader after the @FXML fields are injected: gives the content pane to
     * SceneManager, shows the name and role of the user, hides the menu items a collector cannot use,
     * binds the loading indicator and the connection banner to AppStatus, and opens the first view
     * (the dashboard for an administrator, the monthly readings for a collector).
     */
    @FXML
    private void initialize() {
        SceneManager.setContentPane(content);
        boolean admin = SessionContext.isAdmin();
        userLabel.setText(SessionContext.getFullName() + "\n"
                + UserService.roleName(admin ? Role.ADMIN : Role.COLLECTOR));
        // menu items the role cannot use are hidden (proposal, section 4)
        if (!admin) {
            for (Button adminOnly : List.of(dashboardButton, tariffsButton, billingButton, arrearsButton, cashupButton,
                    zonesButton, usersButton, auditButton)) {
                adminOnly.setVisible(false);
                adminOnly.setManaged(false);
            }
        }
        // loading and error states of the whole window
        busyIndicator.visibleProperty().bind(AppStatus.busyProperty());
        connectionBanner.visibleProperty().bind(AppStatus.connectionLostProperty());
        connectionBanner.managedProperty().bind(AppStatus.connectionLostProperty());

        if (admin) {
            handleDashboard();
        } else {
            handleReadings();
        }
    }

    /**
     * Shows a view in the centre and marks its menu item as the selected one.
     *
     * @param view       the view to show
     * @param menuButton the menu item of that view
     */
    private void open(View view, Button menuButton) {
        SceneManager.showView(view);
        for (Node item : menu.getChildren()) {
            item.getStyleClass().remove("selected");
        }
        menuButton.getStyleClass().add("selected");
    }

    /** Retry button of the "server unreachable" banner: repeats the calls that failed. */
    @FXML
    private void handleRetry() {
        AppStatus.retry();
    }

    /** Dashboard menu item (administrator only): opens the dashboard. */
    @FXML
    private void handleDashboard() {
        open(View.DASHBOARD, dashboardButton);
    }

    /** Subscribers menu item: opens the list of subscribers. */
    @FXML
    private void handleSubscribers() {
        open(View.SUBSCRIBERS, subscribersButton);
    }

    /** "Monthly readings" menu item: opens the reading sheet. */
    @FXML
    private void handleReadings() {
        open(View.READINGS, readingsButton);
    }

    /** Tariffs menu item (administrator only): opens the monthly tariffs. */
    @FXML
    private void handleTariffs() {
        open(View.TARIFFS, tariffsButton);
    }

    /** "Billing run" menu item (administrator only): opens the billing run. */
    @FXML
    private void handleBilling() {
        open(View.BILLING_RUN, billingButton);
    }

    /** "Payment counter" menu item: opens the payment counter. */
    @FXML
    private void handlePayments() {
        open(View.PAYMENT_COUNTER, paymentsButton);
    }

    /** Arrears menu item (administrator only): opens the arrears report. */
    @FXML
    private void handleArrears() {
        open(View.ARREARS, arrearsButton);
    }

    /** Zones menu item (administrator only): opens the zones. */
    @FXML
    private void handleZones() {
        open(View.ZONES, zonesButton);
    }

    /** "Daily cash-up" menu item (administrator only): opens the daily cash-up. */
    @FXML
    private void handleCashup() {
        open(View.CASHUP, cashupButton);
    }

    /** Users menu item (administrator only): opens the user accounts. */
    @FXML
    private void handleUsers() {
        open(View.USERS, usersButton);
    }

    /** Audit log menu item (administrator only): opens the audit trail. */
    @FXML
    private void handleAudit() {
        open(View.AUDIT, auditButton);
    }

    /** "My password" menu item: opens the form to change one's own password. */
    @FXML
    private void handlePassword() {
        open(View.PASSWORD, passwordButton);
    }

    /**
     * "Log out" menu item: asks for a confirmation, then ends the session on this computer and returns
     * to the login screen.
     */
    @FXML
    private void handleLogout() {
        if (Dialogs.confirm("Log out", "Close your session on this computer?", "Log out")) {
            Services.auth().logout();
            SceneManager.showLogin("You are logged out.");
        }
    }
}
