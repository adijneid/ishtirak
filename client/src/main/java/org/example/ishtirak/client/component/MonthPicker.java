package org.example.ishtirak.client.component;

import javafx.scene.control.ComboBox;
import javafx.util.StringConverter;
import org.example.ishtirak.client.session.SessionContext;
import org.example.ishtirak.client.util.Format;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/**
 * Custom control: a ComboBox of billing months (two years back, up to next month) shown as
 * "August 2026". Used directly in FXML: {@code <MonthPicker fx:id="monthBox"/>}.
 * <p>
 * By default the picker is "shared": it starts on the month the user chose on another screen and
 * choosing a month here changes it for the other screens too, so the whole application follows one
 * billing month. With {@code shared="false"} it is an ordinary form field.
 */
public class MonthPicker extends ComboBox<YearMonth> {
    private boolean shared = true;

    /** Creates the picker, filled and positioned on the month of the session. */
    public MonthPicker() {
        List<YearMonth> months = new ArrayList<>();
        YearMonth last = YearMonth.now().plusMonths(1);
        for (int i = 0; i < 27; i++) {
            months.add(last.minusMonths(i));
        }
        YearMonth selected = SessionContext.getSelectedMonth();
        if (!months.contains(selected)) {
            months.add(selected);
        }
        getItems().setAll(months);
        setConverter(new StringConverter<>() {
            /**
             * Called by the ComboBox to show a month in the list and in the button.
             *
             * @param value the month to show
             * @return the month as text, e.g. "August 2026"
             */
            @Override
            public String toString(YearMonth value) {
                return Format.month(value);
            }

            /**
             * Never used in practice: the box is not editable, so no text is converted back.
             *
             * @param text text typed in the box
             * @return always null
             */
            @Override
            public YearMonth fromString(String text) {
                return null;   // not editable
            }
        });
        setValue(selected);
        valueProperty().addListener((obs, old, value) -> {
            if (shared) {
                SessionContext.setSelectedMonth(value);
            }
        });
    }

    /**
     * Tells whether the picker follows the billing month of the session.
     *
     * @return true if choosing a month here changes the month of the other screens
     */
    public boolean isShared() {
        return shared;
    }

    /**
     * Sets whether the picker follows the billing month of the session. Called by the FXMLLoader for
     * the {@code shared} attribute.
     *
     * @param shared false to make the picker an independent form field
     */
    public void setShared(boolean shared) {
        this.shared = shared;
    }
}
