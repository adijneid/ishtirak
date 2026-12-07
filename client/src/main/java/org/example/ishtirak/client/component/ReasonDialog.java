package org.example.ishtirak.client.component;

import javafx.event.ActionEvent;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.VBox;
import org.example.ishtirak.client.navigation.SceneManager;

/**
 * Dialog that asks why an action is taken (e.g. voiding an invoice). A reason is mandatory: the
 * dialog stays open, with a message, until one of acceptable length is typed. Cancelling gives no result.
 */
public class ReasonDialog extends Dialog<String> {
    private final TextField reason = new TextField();
    private final Label message = new Label();

    /**
     * Builds the dialog, owned by the main window. Show it with showAndWait(); the result is the
     * trimmed reason, or empty if the user cancelled.
     *
     * @param title       title of the dialog
     * @param header      the action that needs a reason, shown above the field
     * @param actionLabel text of the confirming button, e.g. "Void invoice"
     * @param maxLength   longest reason the server accepts
     */
    public ReasonDialog(String title, String header, String actionLabel, int maxLength) {
        initOwner(SceneManager.getStage());
        setTitle(title);
        setHeaderText(header);

        reason.setPrefColumnCount(32);
        message.getStyleClass().add("message");
        getDialogPane().setContent(new VBox(6, new Label("Reason"), reason, message));

        ButtonType action = new ButtonType(actionLabel, ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(action, ButtonType.CANCEL);
        // validate before the dialog closes: consuming the event keeps it open
        getDialogPane().lookupButton(action).addEventFilter(ActionEvent.ACTION, event -> {
            FormValidator check = new FormValidator();
            check.required("reason", reason.getText(), "Type the reason");
            check.maxLength("reason", reason.getText(), maxLength);
            if (!check.isValid()) {
                message.setText(check.firstMessage());
                event.consume();
            }
        });
        setResultConverter(button -> button == action ? reason.getText().trim() : null);
        setOnShown(event -> reason.requestFocus());
    }
}
