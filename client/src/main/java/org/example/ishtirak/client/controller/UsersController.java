package org.example.ishtirak.client.controller;

import javafx.fxml.FXML;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;
import org.example.ishtirak.client.component.Columns;
import org.example.ishtirak.client.component.Dialogs;
import org.example.ishtirak.client.component.FormErrors;
import org.example.ishtirak.client.component.FormValidator;
import org.example.ishtirak.client.component.PasswordDialog;
import org.example.ishtirak.client.concurrent.Tasks;
import org.example.ishtirak.client.service.Services;
import org.example.ishtirak.client.service.UserService;
import org.example.ishtirak.common.user.Role;
import org.example.ishtirak.common.user.UserResponse;

import java.util.Optional;

/**
 * Users (admin): list the accounts, add a collector or administrator, rename, change role, enable or
 * disable, and reset a forgotten password. Calls /api/users.
 * Uses UserService for the list (gRPC) and for every change (REST).
 */
public class UsersController {
    private final UserService userService = Services.users();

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

    /**
     * Called by the FXMLLoader after the @FXML fields are injected: registers the error labels of the
     * form, sets up the table columns, fills the role box and shows its roles by their display name,
     * makes a selected row fill the form, empties the form and loads the users.
     */
    @FXML
    private void initialize() {
        errors = new FormErrors(messageLabel)
                .field("username", usernameError)
                .field("fullName", fullNameError)
                .field("role", roleError)
                .field("password", passwordError);
        Columns.text(usernameColumn, UserResponse::username);
        Columns.text(nameColumn, UserResponse::fullName);
        Columns.text(roleColumn, user -> UserService.roleName(user.role()));
        Columns.text(statusColumn, user -> user.active() ? "Enabled" : "Disabled");
        roleBox.getItems().setAll(Role.values());
        roleBox.setConverter(new StringConverter<>() {
            /**
             * Called by the ComboBox to show a role in the list and in the button.
             *
             * @param role the role to show, or null when nothing is selected
             * @return "Administrator" or "Collector"; an empty text for null
             */
            @Override
            public String toString(Role role) {
                return UserService.roleName(role);
            }

            /**
             * Never used in practice: the box is not editable, so no text is converted back.
             *
             * @param text text typed in the box
             * @return always null
             */
            @Override
            public Role fromString(String text) {
                return null;
            }
        });
        userTable.getSelectionModel().selectedItemProperty().addListener((obs, old, user) -> edit(user));
        handleNew();
        load();
    }

    /** Loads the users in the background and fills the table. Called at the start and after a save. */
    private void load() {
        Tasks.run(userService::list, users -> userTable.getItems().setAll(users), null);
    }

    /**
     * Called when the selection of the table changes: puts the user in the form. The username cannot
     * be changed, the password field is hidden and "Reset password" is enabled.
     *
     * @param user the selected user, or null when the selection is lost (the form is then left as it is)
     */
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

    /**
     * Shows or hides the password field of the form. A password is typed only for a new user.
     *
     * @param show true to show the field
     */
    private void showPasswordField(boolean show) {
        passwordBox.setVisible(show);
        passwordBox.setManaged(show);
    }

    /**
     * New button: clears the selection and empties the form for a new user (role Collector, enabled,
     * with a password field). Also called after a save.
     */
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

    /**
     * "Save user" button: validates the form (the username and the password only for a new user), then
     * creates or updates the account in the background. On success the form is emptied, a confirmation
     * is shown and the list is reloaded.
     */
    @FXML
    private void handleSave() {
        UserResponse target = editing;
        String username = usernameField.getText().trim();
        String fullName = fullNameField.getText();
        Role role = roleBox.getValue();
        String password = passwordField.getText();
        boolean active = activeCheck.isSelected();

        FormValidator check = new FormValidator();
        check.required("fullName", fullName, "Type the name of the person");
        check.maxLength("fullName", fullName, 80);
        check.chosen("role", role, "Choose a role");
        if (target == null) {
            check.username("username", username);
            check.password("password", password);
        }
        if (!check.showOn(errors)) {
            return;
        }
        Tasks.run(() -> target == null ? userService.create(username, fullName, role, password)
                        : userService.update(target.id(), fullName, role, active),
                saved -> {
                    handleNew();
                    errors.success("User " + saved.username() + " saved.");
                    load();
                }, errors, saveButton);
    }

    /**
     * "Reset password" button: asks for a new password in a dialog (masked, typed twice) and sets it
     * for the selected user in the background. Does nothing if no user is selected or the dialog is
     * cancelled.
     */
    @FXML
    private void handleResetPassword() {
        UserResponse target = editing;
        if (target == null) {
            return;
        }
        Optional<String> password = new PasswordDialog(
                "New password for " + target.fullName() + " (" + target.username() + ")", "Reset password").showAndWait();
        if (password.isEmpty()) {
            return;
        }
        Tasks.run(() -> {
            userService.resetPassword(target.id(), password.get());
            return target;
        }, done -> Dialogs.info("Password reset", "The new password of " + done.username()
                + " is active. Give it to them in person."), null, resetButton);
    }
}
