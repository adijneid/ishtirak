package org.example.ishtirak.client.component;

import javafx.scene.control.Label;
import org.example.ishtirak.client.util.Format;
import org.example.ishtirak.common.dto.FieldErrorResponse;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The messages of a form: one label under each input for what is wrong with that field, and one
 * general label for everything else (an error that belongs to no field, or the green confirmation
 * after a successful save). It shows field errors the same way whether they come from the client's
 * own validation (FormValidator) or from a 400 answer of the server.
 */
public class FormErrors {
    private final Label general;
    private final Map<String, Label> fields = new HashMap<>();

    /**
     * Creates the messages of a form; register the inputs with {@link #field}.
     *
     * @param general the label for messages that belong to no field, or null if the form has none
     */
    public FormErrors(Label general) {
        this.general = general;
    }

    /**
     * Registers the label of one input.
     *
     * @param name  DTO name of the field, as used in the server's field errors
     * @param label the label under the input
     * @return this object, to chain the registrations
     */
    public FormErrors field(String name, Label label) {
        fields.put(name, label);
        return this;
    }

    /** Removes every message: the general one and the one under each input. */
    public void clear() {
        setGeneral("", false);
        fields.values().forEach(label -> label.setText(""));
    }

    /**
     * Shows field errors under their inputs; errors of unknown fields go to the general label.
     *
     * @param errors  the field errors
     * @param message general message to show when every error found its input
     */
    public void show(List<FieldErrorResponse> errors, String message) {
        clear();
        StringBuilder unmatched = new StringBuilder();
        for (FieldErrorResponse error : errors) {
            Label label = fields.get(error.field());
            if (label != null) {
                label.setText(Format.capitalize(error.message()));
            } else {
                unmatched.append(error.field()).append(" ").append(error.message()).append(". ");
            }
        }
        setGeneral(unmatched.length() > 0 ? unmatched.toString().trim() : message, false);
    }

    /**
     * Shows an error in the general label. The messages under the inputs are left as they are.
     *
     * @param text an error that belongs to no field
     */
    public void message(String text) {
        setGeneral(text, false);
    }

    /**
     * Shows a confirmation in the general label.
     *
     * @param text the confirmation of a successful action, shown in green
     */
    public void success(String text) {
        setGeneral(text, true);
    }

    /**
     * Sets the text of the general label and switches it between the error style and the success
     * style of the stylesheet. Does nothing if the form has no general label.
     *
     * @param text    the text to show; empty to clear the label
     * @param success true for the success style, false for the error style
     */
    private void setGeneral(String text, boolean success) {
        if (general == null) {
            return;
        }
        general.getStyleClass().removeAll("success", "message");
        general.getStyleClass().add(success ? "success" : "message");
        general.setText(text);
    }
}
