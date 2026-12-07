package org.example.ishtirak.client.component;

import javafx.beans.value.ChangeListener;
import javafx.scene.control.TableRow;
import org.example.ishtirak.client.model.ReadingRow;

/**
 * Table row of the reading grid that colours itself after the state of its ReadingRow:
 * red when the reading was rejected, amber for a warning, grey when the month is already invoiced.
 * It follows the state while the row is displayed, so a save repaints the grid without reloading it.
 */
public class ReadingTableRow extends TableRow<ReadingRow> {
    private final ChangeListener<ReadingRow.State> listener = (obs, old, state) -> paint(state);

    /**
     * Called by the TableView when the row is given another ReadingRow (rows are reused while
     * scrolling): stops following the state of the previous item, follows the new one and paints it.
     *
     * @param item  the reading shown in this row, or null
     * @param empty true if the row shows no item
     */
    @Override
    protected void updateItem(ReadingRow item, boolean empty) {
        if (getItem() != null) {
            getItem().stateProperty().removeListener(listener);
        }
        super.updateItem(item, empty);
        if (item == null || empty) {
            paint(null);
        } else {
            item.stateProperty().addListener(listener);
            paint(item.stateProperty().get());
        }
    }

    /**
     * Replaces the colour style class of the row with the one of the given state.
     *
     * @param state the state to show; null or any other state leaves the row without colour
     */
    private void paint(ReadingRow.State state) {
        getStyleClass().removeAll("row-rejected", "row-warning", "row-locked");
        if (state == ReadingRow.State.REJECTED) {
            getStyleClass().add("row-rejected");
        } else if (state == ReadingRow.State.WARNING) {
            getStyleClass().add("row-warning");
        } else if (state == ReadingRow.State.LOCKED) {
            getStyleClass().add("row-locked");
        }
    }
}
