package org.example.ishtirak.client;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import org.example.ishtirak.common.dto.PasswordChangeRequest;

/** My password (every user): change one's own password. Calls POST /api/auth/password. */
public class PasswordController {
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

    @FXML
    private void initialize() {
        errors = new FormErrors(messageLabel)
                .field("currentPassword", currentError)
                .field("newPassword", newError)
                .field("repeat", repeatError);
        userLabel.setText(SessionContext.getFullName() + " (" + SessionContext.getUsername() + ")");
    }

    @FXML
    private void handleSave() {
        // checked here: the server never sees the repeated password
        if (!newField.getText().equals(repeatField.getText())) {
            errors.showField("repeat", "Does not match the new password");
            return;
        }
        PasswordChangeRequest request = new PasswordChangeRequest(currentField.getText(), newField.getText());
        Ui.run(() -> {
            ApiClient.get().changePassword(request);
            return true;
        }, done -> {
            currentField.clear();
            newField.clear();
            repeatField.clear();
            messageLabel.getStyleClass().removeAll("success", "message");
            messageLabel.getStyleClass().add("success");
            messageLabel.setText("Password changed. Use the new one next time you log in.");
        }, errors, saveButton);
        messageLabel.getStyleClass().removeAll("success", "message");
        messageLabel.getStyleClass().add("message");
    }
}
