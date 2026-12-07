package org.example.ishtirak.client.component;

import javafx.beans.property.SimpleObjectProperty;
import javafx.scene.control.TableColumn;

import java.math.BigDecimal;
import java.util.function.Function;

/** Sets up table columns the same way on every screen. */
public final class Columns {

    /** Not used: the class only has static methods and is never instantiated. */
    private Columns() {
    }

    /**
     * Sets up a text column filled from a record accessor.
     *
     * @param column the column to set up
     * @param value  gives the value of a row; null is shown as an empty cell
     * @param <S>    type of the table's rows
     */
    public static <S> void text(TableColumn<S, String> column, Function<S, Object> value) {
        column.setCellValueFactory(cell -> {
            Object v = value.apply(cell.getValue());
            return new SimpleObjectProperty<>(v == null ? "" : v.toString());
        });
    }

    /**
     * Sets up a right-aligned figure column ({@link FigureCell}) that sorts by the number, not by its text.
     *
     * @param column the column to set up
     * @param value  gives the number of a row
     * @param format how to show the number, e.g. {@code Format::lbp}
     * @param <S>    type of the table's rows
     */
    public static <S> void figure(TableColumn<S, BigDecimal> column, Function<S, BigDecimal> value,
                                  Function<BigDecimal, String> format) {
        column.setCellValueFactory(cell -> new SimpleObjectProperty<>(value.apply(cell.getValue())));
        column.setCellFactory(c -> new FigureCell<>(format));
        column.getStyleClass().add("figure");
    }
}
