package org.example.ishtirak.client.model;

import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import org.example.ishtirak.client.util.Format;
import org.example.ishtirak.common.reading.ReadingSheetRow;

import java.math.BigDecimal;

/**
 * View-model of one editable line of the reading grid: the server's sheet row plus what the collector
 * typed, and the state that decides the colour of the line.
 */
public class ReadingRow {
    /** What happened to the line; the grid paints REJECTED red, WARNING amber and LOCKED grey. */
    public enum State { NORMAL, SAVED, WARNING, REJECTED, LOCKED }

    private final ReadingSheetRow sheet;
    private final StringProperty input = new SimpleStringProperty("");
    private final StringProperty note = new SimpleStringProperty("");
    private final ObjectProperty<State> state = new SimpleObjectProperty<>(State.NORMAL);

    /**
     * @param sheet the line as the server sent it
     */
    public ReadingRow(ReadingSheetRow sheet) {
        this.sheet = sheet;
        if (sheet.currentReading() != null) {
            input.set(sheet.currentReading().toPlainString());
        }
        if (sheet.invoiced()) {
            state.set(State.LOCKED);
            note.set("Invoiced, locked");
        }
    }

    /**
     * @return the line as the server sent it (subscriber, meter, previous and saved reading)
     */
    public ReadingSheetRow getSheet() {
        return sheet;
    }

    /**
     * @return the text of the "current reading" cell
     */
    public StringProperty inputProperty() {
        return input;
    }

    /**
     * @return the remark shown next to the reading (why it was rejected, a warning, "locked")
     */
    public StringProperty noteProperty() {
        return note;
    }

    /**
     * @return the state of the line
     */
    public ObjectProperty<State> stateProperty() {
        return state;
    }

    /**
     * @return true if the month is already invoiced for this meter, so the reading cannot change
     */
    public boolean isLocked() {
        return sheet.invoiced();
    }

    /**
     * The collector typed a reading: keeps the text and forgets the result of an earlier save.
     *
     * @param text what was typed
     */
    public void type(String text) {
        if (text != null && !text.equals(input.get())) {
            input.set(text);
            mark(State.NORMAL, "");
        }
    }

    /**
     * @return true if something was typed that differs from the reading the server has
     */
    public boolean isChanged() {
        String text = input.get() == null ? "" : input.get().trim();
        if (text.isEmpty()) {
            return false;
        }
        if (sheet.currentReading() == null) {
            return true;
        }
        try {
            return Format.decimal(text).compareTo(sheet.currentReading()) != 0;
        } catch (NumberFormatException e) {
            return true;
        }
    }

    /**
     * @return the typed reading as a number
     * @throws NumberFormatException if what was typed is not a number
     */
    public BigDecimal typedValue() {
        return Format.decimal(input.get());
    }

    /**
     * @param newState the new state of the line
     * @param message  the remark to show next to the reading
     */
    public void mark(State newState, String message) {
        state.set(newState);
        note.set(message);
    }
}
