package org.example.ishtirak.client.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import org.example.ishtirak.client.component.FormErrors;
import org.example.ishtirak.client.component.FormValidator;
import org.example.ishtirak.client.concurrent.Tasks;
import org.example.ishtirak.client.service.AuthService;
import org.example.ishtirak.client.service.Services;
import org.example.ishtirak.client.session.SessionContext;

/**
 * My password (every user): change one's own password. Calls POST /api/auth/password.
 * Uses AuthService for the call.
 */
public class PasswordController {
    private final AuthService authService = Services.auth();

    @FXML
    private Label userLabel;
    @FXML
    private PasswordField currentField;
    @FXML
    private Label currentError;
    @FXML
    private PasswordField newField;
    @FXML
    private Label newError;
    @FXML
    private PasswordField repeatField;
    @FXML
    private Label repeatError;
    @FXML
    private Button saveButton;
    @FXML
    private Label messageLabel;

    private FormErrors errors;

    /**
     * Called by the FXMLLoader after the @FXML fields are injected: registers the error labels of the
     * form and shows the name and username of the logged-in user.
     */
    @FXML
    private void initialize() {
        errors = new FormErrors(messageLabel)
                .field("currentPassword", currentError)
                .field("newPassword", newError)
                .field("repeat", repeatError);
        userLabel.setText(SessionContext.getFullName() + " (" + SessionContext.getUsername() + ")");
    }

    /**
     * "Change password" button, or Enter in the repeat field: validates the three fields, then changes
     * the password in the background. On success the fields are emptied and a confirmation is shown.
     */
    @FXML
    private void handleSave() {
        String current = currentField.getText();
        String replacement = newField.getText();
        FormValidator check = new FormValidator();
        check.required("currentPassword", current, "Type your current password");
        check.password("newPassword", replacement);
        // checked only here: the server never sees the repeated password
        check.same("repeat", replacement, repeatField.getText(), "Does not match the new password");
        if (!check.showOn(errors)) {
            return;
        }
        Tasks.run(() -> {
            authService.changePassword(current, replacement);
            return true;
        }, done -> {
            currentField.clear();
            newField.clear();
            repeatField.clear();
            errors.success("Password changed. Use the new one next time you log in.");
        }, errors, saveButton);
    }
}
