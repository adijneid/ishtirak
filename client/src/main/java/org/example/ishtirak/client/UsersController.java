package org.example.ishtirak.client;

import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import org.example.ishtirak.common.dto.PasswordResetRequest;
import org.example.ishtirak.common.dto.UserCreateRequest;
import org.example.ishtirak.common.dto.UserResponse;
import org.example.ishtirak.common.dto.UserUpdateRequest;
import org.example.ishtirak.common.model.Role;

import java.util.Optional;

/**
 * Users (admin): list the accounts, add a collector or administrator, rename, change role, enable or
 * disable, and reset a forgotten password. Calls /api/users.
 */
public class UsersController {
    @FXML
    private TableView<UserResponse> userTable;
    @FXML
    private TableColumn<UserResponse, String> usernameColumn;
    @FXML
    private TableColumn<UserResponse, String> nameColumn;
    @FXML
    private TableColumn<UserResponse, String> roleColumn;
    @FXML
    private TableColumn<UserResponse, String> statusColumn;
    @FXML
    private Label formTitle;
    @FXML
    private TextField usernameField;
    @FXML
    private Label usernameError;
    @FXML
    private TextField fullNameField;
    @FXML
    private Label fullNameError;
    @FXML
    private ComboBox<Role> roleBox;
    @FXML
    private Label roleError;
    @FXML
    private VBox passwordBox;
    @FXML
    private PasswordField passwordField;
    @FXML
    private Label passwordError;
    @FXML
    private CheckBox activeCheck;
    @FXML
    private Button saveButton;
    @FXML
    private Button resetButton;
    @FXML
    private Label messageLabel;

    private FormErrors errors;
    /** The user being edited, or null for a new user. */
    private UserResponse editing;

    @FXML
    private void initialize() {
        errors = new FormErrors(messageLabel)
                .field("username", usernameError)
                .field("fullName", fullNameError)
                .field("role", roleError)
                .field("password", passwordError);
        Ui.column(usernameColumn, UserResponse::username);
        Ui.column(nameColumn, UserResponse::fullName);
        Ui.column(roleColumn, u -> roleName(u.role()));
        Ui.column(statusColumn, u -> u.active() ? "Enabled" : "Disabled");
        roleBox.getItems().setAll(Role.values());
        roleBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(Role role) {
                return roleName(role);
            }

            @Override
            public Role fromString(String text) {
                return null;
            }
        });
        userTable.getSelectionModel().selectedItemProperty().addListener((obs, o, user) -> edit(user));
        handleNew();
        load();
    }

    static String roleName(Role role) {
        return role == null ? "" : role == Role.ADMIN ? "Administrator" : "Collector";
    }

    private void load() {
        Ui.run(() -> ApiClient.get().getUsers(), users -> userTable.getItems().setAll(users), null);
    }

    private void edit(UserResponse user) {
        errors.clear();
        if (user == null) {
            return;
        }
        editing = user;
        formTitle.setText("Edit " + user.username());
        usernameField.setText(user.username());
        usernameField.setDisable(true);   // the username never changes
        fullNameField.setText(user.fullName());
        roleBox.setValue(user.role());
        activeCheck.setSelected(user.active());
        activeCheck.setDisable(false);
        showPasswordField(false);
        resetButton.setDisable(false);
    }

    private void showPasswordField(boolean show) {
        passwordBox.setVisible(show);
        passwordBox.setManaged(show);
    }

    @FXML
    private void handleNew() {
        editing = null;
        userTable.getSelectionModel().clearSelection();
        formTitle.setText("New user");
        usernameField.clear();
        usernameField.setDisable(false);
        fullNameField.clear();
        roleBox.setValue(Role.COLLECTOR);
        passwordField.clear();
        showPasswordField(true);
        activeCheck.setSelected(true);
        activeCheck.setDisable(true);   // a new account is always enabled
        resetButton.setDisable(true);
        errors.clear();
    }

    @FXML
    private void handleSave() {
        UserResponse target = editing;
        Ui.run(() -> target == null
                        ? ApiClient.get().createUser(new UserCreateRequest(usernameField.getText().trim(),
                        fullNameField.getText(), roleBox.getValue(), passwordField.getText()))
                        : ApiClient.get().updateUser(target.id(), new UserUpdateRequest(fullNameField.getText(),
                        roleBox.getValue(), activeCheck.isSelected())),
                saved -> {
                    handleNew();
                    messageStyle(true);
                    messageLabel.setText("User " + saved.username() + " saved.");
                    load();
                },
                errors, saveButton);
        messageStyle(false);
    }

    /** Asks for a new password in a dialog (masked) and sets it for the selected user. */
    @FXML
    private void handleResetPassword() {
        UserResponse target = editing;
        if (target == null) {
            return;
        }
        Dialog<String> dialog = new Dialog<>();
        dialog.initOwner(SceneManager.getStage());
        dialog.setTitle("Reset password");
        dialog.setHeaderText("New password for " + target.fullName() + " (" + target.username() + ")");
        PasswordField first = new PasswordField();
        PasswordField second = new PasswordField();
        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        grid.addRow(0, new Label("New password"), first);
        grid.addRow(1, new Label("Repeat it"), second);
        dialog.getDialogPane().setContent(grid);
        ButtonType reset = new ButtonType("Reset password", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(reset, ButtonType.CANCEL);
        dialog.setResultConverter(button -> button == reset ? first.getText() : null);
        Optional<String> password = dialog.showAndWait();
        if (password.isEmpty()) {
            return;
        }
        if (!password.get().equals(second.getText())) {
            Ui.alert(Alert.AlertType.WARNING, "Passwords differ", "The two passwords are not the same. Nothing was changed.");
            return;
        }
        Ui.run(() -> {
            ApiClient.get().resetPassword(target.id(), new PasswordResetRequest(password.get()));
            return target;
        }, done -> Ui.info("Password reset", "The new password of " + done.username()
                + " is active. Give it to them in person."), null, resetButton);
    }

    /** Green for success, red for errors, keeping the Label's own style class. */
    private void messageStyle(boolean success) {
        messageLabel.getStyleClass().removeAll("success", "message");
        messageLabel.getStyleClass().add(success ? "success" : "message");
    }
}
