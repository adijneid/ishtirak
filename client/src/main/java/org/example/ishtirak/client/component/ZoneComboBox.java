package org.example.ishtirak.client.component;

import javafx.scene.control.ComboBox;
import javafx.util.StringConverter;
import org.example.ishtirak.common.zone.ZoneResponse;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Custom control: a ComboBox of zones that shows their names (rural zones are marked). Used directly
 * in FXML: {@code <ZoneComboBox fx:id="zoneBox" allLabel="All zones"/>}.
 * When {@code allLabel} is set, the list starts with an extra entry of that name meaning "no zone
 * filter"; {@link #getZoneId()} is null while it is selected.
 */
public class ZoneComboBox extends ComboBox<ZoneResponse> {
    /** The "all zones" entry: a zone without an id. */
    private static final ZoneResponse ALL = new ZoneResponse(null, "", false, 0);

    private String allLabel;

    /** Creates an empty box; fill it with {@link #setZones}. */
    public ZoneComboBox() {
        setConverter(new StringConverter<>() {
            /**
             * Called by the ComboBox to show a zone in the list and in the button.
             *
             * @param zone the entry to show, or null when nothing is selected
             * @return the zone's name, with " (rural)" for a rural zone; the "all zones" label for the
             *         extra entry; an empty text for null
             */
            @Override
            public String toString(ZoneResponse zone) {
                if (zone == null) {
                    return "";
                }
                return zone.id() == null ? allLabel : zone.name() + (zone.isRural() ? " (rural)" : "");
            }

            /**
             * Never used in practice: the box is not editable, so no text is converted back.
             *
             * @param text text typed in the box
             * @return always null
             */
            @Override
            public ZoneResponse fromString(String text) {
                return null;   // not editable
            }
        });
    }

    /**
     * Gives the label of the extra first entry.
     *
     * @return the text of the "all zones" entry, or null if the box has none
     */
    public String getAllLabel() {
        return allLabel;
    }

    /**
     * Sets the label of the extra first entry. Called by the FXMLLoader for the {@code allLabel}
     * attribute; it takes effect at the next {@link #setZones}.
     *
     * @param allLabel text of an extra first entry meaning "all zones"; null for none
     */
    public void setAllLabel(String allLabel) {
        this.allLabel = allLabel;
    }

    /**
     * Fills the box, keeping the current selection when that zone is still in the list;
     * otherwise the first entry is selected.
     *
     * @param zones the zones to offer
     */
    public void setZones(List<ZoneResponse> zones) {
        List<ZoneResponse> items = new ArrayList<>();
        if (allLabel != null) {
            items.add(ALL);
        }
        items.addAll(zones);
        Integer previous = getZoneId();
        getItems().setAll(items);
        setValue(items.stream().filter(zone -> Objects.equals(zone.id(), previous)).findFirst()
                .orElse(items.isEmpty() ? null : items.get(0)));
    }

    /**
     * Gives the selected zone as the id to send to the server.
     *
     * @return id of the selected zone; null when nothing or the "all zones" entry is selected
     */
    public Integer getZoneId() {
        return getValue() == null ? null : getValue().id();
    }

    /**
     * Selects a zone by its id.
     *
     * @param id id of the zone to select; an unknown id clears the selection
     */
    public void selectZone(Integer id) {
        setValue(getItems().stream().filter(zone -> Objects.equals(zone.id(), id)).findFirst().orElse(null));
    }
}
