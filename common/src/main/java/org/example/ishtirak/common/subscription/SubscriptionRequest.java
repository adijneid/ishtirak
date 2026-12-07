package org.example.ishtirak.common.subscription;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Body of POST /api/subscriptions and PUT /api/subscriptions/{id} (request).
 *
 * @param subscriberId   the owner; cannot change on update
 * @param meterSerial    serial number of the meter, unique (case-insensitive)
 * @param amperage       subscribed amperage in A: 5 to 60, multiple of 5
 * @param initialReading meter value in kWh when the subscription starts, at most one decimal
 * @param startDate      first day of the subscription (yyyy-MM-dd)
 */
public record SubscriptionRequest(
        @NotNull
        Integer subscriberId,
        @NotBlank
        @Size(max = 30)
        String meterSerial,
        @NotNull
        @Min(5)
        @Max(60)
        Integer amperage,
        @NotNull
        @DecimalMin("0.0")
        @Digits(integer = 9, fraction = 1)
        BigDecimal initialReading,
        @NotNull
        LocalDate startDate
) {
}
