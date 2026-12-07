package org.example.ishtirak.client.component;

import javafx.scene.control.TableCell;

import java.math.BigDecimal;
import java.util.function.Function;

/**
 * Table cell for amounts and quantities: shows the number formatted (thousands separators, unit)
 * while the column keeps the BigDecimal itself, so sorting is by value and not by text.
 *
 * @param <S> type of the table's rows
 */
public class FigureCell<S> extends TableCell<S, BigDecimal> {
    private final Function<BigDecimal, String> format;

    /**
     * Creates the cell.
     *
     * @param format how to show a value, e.g. {@code Format::lbp}
     */
    public FigureCell(Function<BigDecimal, String> format) {
        this.format = format;
    }

    /**
     * Called by the TableView when the cell gets another value: shows the formatted number, or
     * nothing for an empty cell.
     *
     * @param item  the number of the row, or null
     * @param empty true if the cell belongs to no row
     */
    @Override
    protected void updateItem(BigDecimal item, boolean empty) {
        super.updateItem(item, empty);
        setText(empty || item == null ? "" : format.apply(item));
    }
}
