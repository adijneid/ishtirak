package org.example.ishtirak.client.component;

import javafx.event.ActionEvent;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.layout.GridPane;
import org.example.ishtirak.client.navigation.SceneManager;

/**
 * Dialog that asks for a new password twice (masked). It stays open, with a message, until the two
 * entries are valid and equal, so its result is always a usable password; cancelling gives no result.
 */
public class PasswordDialog extends Dialog<String> {
    private final PasswordField first = new PasswordField();
    private final PasswordField second = new PasswordField();
    private final Label message = new Label();

    /**
     * Builds the dialog, owned by the main window. Show it with showAndWait(); the result is the new
     * password, or empty if the user cancelled.
     *
     * @param header      who the password is for, shown above the fields
     * @param actionLabel text of the confirming button, e.g. "Reset password"
     */
    public PasswordDialog(String header, String actionLabel) {
        initOwner(SceneManager.getStage());
        setTitle(actionLabel);
        setHeaderText(header);

        message.getStyleClass().add("message");
        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(8);
        grid.addRow(0, new Label("New password"), first);
        grid.addRow(1, new Label("Repeat it"), second);
        grid.add(message, 0, 2, 2, 1);
        getDialogPane().setContent(grid);

        ButtonType action = new ButtonType(actionLabel, ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(action, ButtonType.CANCEL);
        // validate before the dialog closes: consuming the event keeps it open
        getDialogPane().lookupButton(action).addEventFilter(ActionEvent.ACTION, event -> {
            FormValidator check = new FormValidator();
            check.password("password", first.getText());
            check.same("repeat", first.getText(), second.getText(), "The two passwords are not the same");
            if (!check.isValid()) {
                message.setText(check.firstMessage());
                event.consume();
            }
        });
        setResultConverter(button -> button == action ? first.getText() : null);
        setOnShown(event -> first.requestFocus());
    }
}
