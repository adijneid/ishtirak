package org.example.ishtirak.server.reading;

import org.example.ishtirak.common.reading.ReadingSheetRow;
import org.example.ishtirak.server.subscription.Subscription;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Converts subscriptions and their readings into the reading DTOs of the common module. Used by
 * ReadingService.
 */
@Component
public class ReadingMapper {
    /**
     * Builds one row of the reading sheet of a zone.
     *
     * @param subscription    the subscription (meter), with its subscriber already loaded
     * @param previousReading the last reading before the month (or the initial reading of the meter)
     * @param currentReading  the reading of the month; null if it was not entered yet
     * @param invoiced        true if a non-void invoice already uses the reading of the month
     * @return the row as sent to the client
     */
    public ReadingSheetRow toSheetRow(Subscription subscription, BigDecimal previousReading,
                                      BigDecimal currentReading, boolean invoiced) {
        return new ReadingSheetRow(
                subscription.getId(),
                subscription.getSubscriber().getId(),
                subscription.getSubscriber().getFullName(),
                subscription.getMeterSerial(),
                subscription.getAmperage(),
                previousReading,
                currentReading,
                invoiced);
    }
}
