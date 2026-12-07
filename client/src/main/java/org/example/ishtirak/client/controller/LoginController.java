package org.example.ishtirak.client.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.TextField;
import org.example.ishtirak.client.component.FormErrors;
import org.example.ishtirak.client.component.FormValidator;
import org.example.ishtirak.client.concurrent.Tasks;
import org.example.ishtirak.client.navigation.SceneManager;
import org.example.ishtirak.client.service.AuthService;
import org.example.ishtirak.client.service.Services;

/**
 * V1 Login: asks for the username and the password and opens the main window.
 * Uses AuthService for the login call.
 */
public class LoginController {
    private final AuthService authService = Services.auth();

    @FXML
    private TextField usernameField;

    @FXML
    private PasswordField passwordField;

    @FXML
    private Label usernameError;

    @FXML
    private Label passwordError;

    @FXML
    private Label messageLabel;

    @FXML
    private Button loginButton;

    @FXML
    private ProgressIndicator loginProgress;

    private FormErrors errors;

    /**
     * Called by the FXMLLoader after the @FXML fields are injected: registers the error labels of the
     * form, shows the spinner while the login button is disabled, and shows why the previous session
     * ended, if it did.
     */
    @FXML
    private void initialize() {
        errors = new FormErrors(messageLabel)
                .field("username", usernameError)
                .field("password", passwordError);
        // Tasks.run disables the button exactly while the login call runs, so the spinner follows it
        loginProgress.visibleProperty().bind(loginButton.disableProperty());
        // why the previous session ended ("Your session has ended", "You are logged out"), if it did
        String message = SceneManager.takeLoginMessage();
        if (message != null) {
            messageLabel.setText(message);
        }
    }

    /**
     * "Log in" button, or Enter in the username or password field: checks that both fields are filled,
     * then logs in in the background and opens the main window. A refused login is shown on the form.
     */
    @FXML
    private void handleLogin() {
        String username = usernameField.getText();
        String password = passwordField.getText();
        FormValidator check = new FormValidator();
        check.required("username", username, "Type your username");
        check.required("password", password, "Type your password");
        if (!check.showOn(errors)) {
            return;
        }
        Tasks.run(() -> authService.login(username, password), login -> SceneManager.showMain(),
                errors, loginButton, usernameField, passwordField);
    }

    /** Clear button: empties both fields and removes the messages of the form. */
    @FXML
    private void handleClear() {
        usernameField.clear();
        passwordField.clear();
        errors.clear();
    }
}
