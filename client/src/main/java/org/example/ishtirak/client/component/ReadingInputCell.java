package org.example.ishtirak.client.component;

import javafx.scene.control.TextField;
import javafx.scene.control.cell.TextFieldTableCell;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.util.converter.DefaultStringConverter;
import org.example.ishtirak.client.model.ReadingRow;

/**
 * Table cell in which the collector types a meter reading. It differs from a plain
 * TextFieldTableCell in two ways: a row that is already invoiced cannot be edited, and what was typed
 * is kept when the edit ends by clicking elsewhere (only Escape discards it).
 */
public class ReadingInputCell extends TextFieldTableCell<ReadingRow, String> {
    /** The row this edit started on (the cell may be reused for another row before the edit ends). */
    private ReadingRow editedRow;
    private TextField editor;
    private boolean escapePressed;

    /** Creates the cell; the text is shown and edited as it is. */
    public ReadingInputCell() {
        super(new DefaultStringConverter());
    }

    /**
     * Called by the TableView when the user starts editing the cell (click or typing). Does nothing
     * for an empty row or a locked (already invoiced) row. Otherwise opens the text field, remembers
     * the row and watches the Escape key.
     */
    @Override
    public void startEdit() {
        ReadingRow row = getTableRow() == null ? null : getTableRow().getItem();
        if (row == null || row.isLocked()) {
            return;
        }
        super.startEdit();
        if (isEditing() && getGraphic() instanceof TextField field) {
            editedRow = row;
            escapePressed = false;
            if (editor != field) {
                editor = field;
                // Escape means "forget what I typed"; anything else that ends the edit keeps it
                field.addEventFilter(KeyEvent.KEY_PRESSED, key -> {
                    if (key.getCode() == KeyCode.ESCAPE) {
                        escapePressed = true;
                    }
                });
            }
        }
    }

    /**
     * Called by the TableView when the edit ends without Enter.
     * A TextFieldTableCell only commits on Enter: clicking another row, the Save button or anywhere else
     * cancels the edit. Keep the typed text instead of losing it. The row is updated only once the edit
     * has ended, never while typing (updating the cell during typing moves the caret to the start).
     */
    @Override
    public void cancelEdit() {
        ReadingRow row = editedRow;
        String typed = editor == null ? null : editor.getText();
        boolean discard = escapePressed;
        editedRow = null;
        escapePressed = false;
        super.cancelEdit();
        if (row != null && !discard && typed != null) {
            row.type(typed);
        }
    }

    /**
     * Called when the user presses Enter: the edit ends normally and the column's commit handler
     * receives the text.
     *
     * @param value the text typed in the cell
     */
    @Override
    public void commitEdit(String value) {
        editedRow = null;
        super.commitEdit(value);
    }
}
