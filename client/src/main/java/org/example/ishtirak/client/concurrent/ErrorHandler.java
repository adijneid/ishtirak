package org.example.ishtirak.client.concurrent;

import org.example.ishtirak.client.api.ApiException;
import org.example.ishtirak.client.component.Dialogs;
import org.example.ishtirak.client.component.FormErrors;
import org.example.ishtirak.client.model.AppStatus;
import org.example.ishtirak.client.navigation.SceneManager;
import org.example.ishtirak.client.session.SessionContext;

import java.lang.System.Logger.Level;
import java.lang.System.Logger;
import java.util.Map;

/**
 * The one place where a failed service call (REST or gRPC) is turned into something the user
 * understands. The user never sees a stack trace or a technical message: details go to the log.
 * <pre>
 * server unreachable / timeout -> banner with Retry (or a message on the login form)
 * 400 validation               -> messages under the inputs of the form
 * 401 session expired          -> back to the login screen
 * 403 / 404                    -> short warning
 * 409 business rule            -> explanation in plain language
 * anything else                -> generic error message
 * </pre>
 */
public final class ErrorHandler {
    private static final Logger LOG = System.getLogger(ErrorHandler.class.getName());

    /** Plain-language explanations of the 409 business codes of the proposal. */
    private static final Map<String, String> CONFLICTS = Map.ofEntries(
            Map.entry("DUPLICATE_NAME", "Another zone already has this name."),
            Map.entry("ZONE_IN_USE", "This zone still has subscribers. Move or remove them before deleting the zone."),
            Map.entry("DUPLICATE_PHONE", "Another subscriber already uses this phone number."),
            Map.entry("HAS_OPEN_ITEMS", "The subscriber still has an active meter or an unpaid balance."),
            Map.entry("SUBSCRIBER_CLOSED", "The subscriber is closed, so no meter can be added or changed."),
            Map.entry("DUPLICATE_METER", "This meter serial number is already registered."),
            Map.entry("INVALID_END_DATE", "The end date must be on or after the start date and the last reading."),
            Map.entry("SUBSCRIPTION_HAS_READINGS", "Readings exist, so the initial reading and start date are fixed."),
            Map.entry("DUPLICATE_MONTH", "A tariff for this month already exists."),
            Map.entry("TARIFF_LOCKED", "Invoices were already issued with this tariff, so it can no longer change."),
            Map.entry("INVOICE_HAS_PAYMENTS", "Payments were recorded on this invoice, so it cannot be voided."),
            Map.entry("INVOICE_VOID", "This invoice is void."),
            Map.entry("OVERPAYMENT", "The amount is more than what is still owed on this invoice."),
            Map.entry("BILLING_IN_PROGRESS", "The invoices of this month are being generated right now. Wait for that run to finish."),
            Map.entry("CONCURRENT_UPDATE", "Someone else changed this record at the same time. Reload it and try again."),
            Map.entry("DUPLICATE_USERNAME", "Another user already has this username."),
            Map.entry("OWN_ACCOUNT", "You cannot change your own role or disable your own account. "
                    + "Ask another administrator to do it.")
    );

    /** Not used: the class only has static methods and is never instantiated. */
    private ErrorHandler() {
    }

    /**
     * Shows a failed call to the user. Must be called on the JavaFX Application Thread.
     * Called by {@link Tasks} when a background call fails. Nothing is thrown: an exception that is
     * not an ApiException is logged and shown as a generic error.
     *
     * @param error the exception of the call
     * @param form  form whose labels show field messages, or null if the call did not come from a form
     * @param retry how to repeat the call once the server is reachable again, or null
     */
    public static void handle(Throwable error, FormErrors form, Runnable retry) {
        if (!(error instanceof ApiException api)) {
            LOG.log(Level.ERROR, "Unexpected error in a service call", error);
            Dialogs.error("Something went wrong", "The application could not complete this action. "
                    + "Try again, and contact the administrator if it keeps happening.");
            return;
        }
        boolean loggedIn = SessionContext.isLoggedIn();
        if (api.isConnectionLost()) {
            if (loggedIn) {
                AppStatus.connectionLost(retry);
            } else if (form != null) {
                form.message("The server cannot be reached. Check that it is running and try again.");
            } else {
                Dialogs.error("No connection", "The server cannot be reached.");
            }
            return;
        }
        // the administrator disabled this account while it was logged in: end the session
        if ("ACCOUNT_DISABLED".equals(api.getCode()) && loggedIn) {
            sessionEnded("This account has been disabled. Ask the administrator to enable it.");
            return;
        }
        // a refused login is not an expired session
        if (!loggedIn && form != null && ("INVALID_CREDENTIALS".equals(api.getCode())
                || "ACCOUNT_DISABLED".equals(api.getCode()))) {
            form.message("ACCOUNT_DISABLED".equals(api.getCode())
                    ? "This account is disabled. Ask the administrator to enable it."
                    : "Wrong username or password.");
            return;
        }
        switch (api.getStatus()) {
            case 400 -> {
                if (form != null) {
                    form.show(api.getFieldErrors(), "Please correct the highlighted fields.");
                } else {
                    StringBuilder text = new StringBuilder();
                    api.getFieldErrors().forEach(f -> text.append(f.field()).append(" ").append(f.message()).append("\n"));
                    Dialogs.warn("Check the values", text.length() == 0 ? api.getMessage() : text.toString());
                }
            }
            case 401 -> sessionEnded("Your session has ended. Please log in again.");
            case 403 -> Dialogs.warn("Not allowed", api.getMessage());
            case 404 -> Dialogs.warn("Not found", api.getMessage());
            case 409 -> Dialogs.warn("Action refused",
                    CONFLICTS.getOrDefault(api.getCode(), "") + "\n\n" + api.getMessage());
            default -> Dialogs.error("Server error",
                    "The server could not complete the request (" + api.getCode() + "). Try again, and contact the "
                            + "administrator if it keeps happening.");
        }
    }

    /**
     * Ends the session on this computer and returns to the login screen. Called after a 401 answer
     * or when the account was disabled while logged in.
     *
     * @param message shown on the login screen, explaining why
     */
    public static void sessionEnded(String message) {
        SessionContext.clear();
        AppStatus.reset();
        SceneManager.showLogin(message);
    }
}
