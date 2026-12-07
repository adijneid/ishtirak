package org.example.ishtirak.client.component;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import org.example.ishtirak.client.navigation.SceneManager;

import java.util.Optional;

/** The message and confirmation dialogs of the application, all owned by the main window. */
public final class Dialogs {

    /** Not used: the class only has static methods and is never instantiated. */
    private Dialogs() {
    }

    /**
     * Shows a message and waits until the user closes it.
     *
     * @param type  kind of message (information, warning, error)
     * @param title title and header of the dialog
     * @param text  the message
     */
    public static void alert(Alert.AlertType type, String title, String text) {
        Alert alert = new Alert(type, text, ButtonType.OK);
        alert.setTitle(title);
        alert.setHeaderText(title);
        alert.initOwner(SceneManager.getStage());
        alert.showAndWait();
    }

    /**
     * Shows an information message and waits until the user closes it.
     *
     * @param title title and header of the dialog
     * @param text  the information to show
     */
    public static void info(String title, String text) {
        alert(Alert.AlertType.INFORMATION, title, text);
    }

    /**
     * Shows a warning and waits until the user closes it.
     *
     * @param title title and header of the dialog
     * @param text  the warning to show
     */
    public static void warn(String title, String text) {
        alert(Alert.AlertType.WARNING, title, text);
    }

    /**
     * Shows an error message and waits until the user closes it.
     *
     * @param title title and header of the dialog
     * @param text  the error to show, in plain language
     */
    public static void error(String title, String text) {
        alert(Alert.AlertType.ERROR, title, text);
    }

    /**
     * Asks before a destructive or bulk action and waits for the answer.
     *
     * @param title       title and header of the dialog
     * @param text        what will happen
     * @param actionLabel text of the button that confirms, e.g. "Delete zone"
     * @return true if the user confirmed, false if they cancelled or closed the dialog
     */
    public static boolean confirm(String title, String text, String actionLabel) {
        ButtonType action = new ButtonType(actionLabel, ButtonType.OK.getButtonData());
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, text, action, ButtonType.CANCEL);
        alert.setTitle(title);
        alert.setHeaderText(title);
        alert.initOwner(SceneManager.getStage());
        Optional<ButtonType> answer = alert.showAndWait();
        return answer.isPresent() && answer.get() == action;
    }
}
