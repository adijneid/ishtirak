package org.example.ishtirak.client.model;

import org.example.ishtirak.common.billing.MissingReading;

import java.util.List;

/**
 * What a billing run of a month would find, shown before the administrator starts it.
 *
 * @param missing  active meters that have no reading for the month yet
 * @param ready    readings that will be invoiced
 * @param invoiced readings that already have an invoice and will be skipped
 */
public record BillingPreview(List<MissingReading> missing, int ready, int invoiced) {

    /**
     * @return the preview in one sentence, for the line above the list
     */
    public String summary() {
        return ready + " readings ready to bill, " + invoiced + " already invoiced, "
                + missing.size() + " meters without a reading.";
    }
}
