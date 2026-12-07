package org.example.ishtirak.common.reading;

import java.math.BigDecimal;

/**
 * One line of the reading sheet, returned by GET /api/readings/sheet (response).
 *
 * @param subscriptionId  id of the subscription (meter) of the line
 * @param subscriberId    id of the subscriber who owns it
 * @param subscriber      subscriber full name
 * @param meterSerial     serial number of the meter to read
 * @param amperage       subscribed amperage, in A
 * @param previousReading last reading before the month (or the initial reading), in kWh
 * @param currentReading  reading of the month in kWh; null if not entered yet
 * @param invoiced        true if this reading is already invoiced, so it can no longer change
 */
public record ReadingSheetRow(
        Integer subscriptionId,
        Integer subscriberId,
        String subscriber,
        String meterSerial,
        int amperage,
        BigDecimal previousReading,
        BigDecimal currentReading,
        boolean invoiced
) {
}
