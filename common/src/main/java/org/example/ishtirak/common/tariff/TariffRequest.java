package org.example.ishtirak.common.tariff;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.YearMonth;

/**
 * Body of POST /api/tariffs and PUT /api/tariffs/{id} (request): the tariff of one month.
 * Amounts are Lebanese pounds (LBP), whole numbers.
 *
 * @param billingMonth   the month the tariff applies to (yyyy-MM); one tariff per month
 * @param pricePerKwh    price of one kWh, more than 0
 * @param fee5a          monthly fixed fee for 5 A, more than 0
 * @param fee10a         monthly fixed fee for 10 A, more than 0
 * @param feePerExtra5a  fee added for every 5 A above 10 A, more than 0
 * @param ruralUpliftPct extra percent on the energy charge in rural zones: 0 to 100, at most one decimal
 */
public record TariffRequest(
        @NotNull
        YearMonth billingMonth,
        @NotNull
        @Positive
        @Digits(integer = 12, fraction = 0)
        BigDecimal pricePerKwh,
        @NotNull
        @Positive
        @Digits(integer = 12, fraction = 0)
        BigDecimal fee5a,
        @NotNull
        @Positive
        @Digits(integer = 12, fraction = 0)
        BigDecimal fee10a,
        @NotNull
        @Positive
        @Digits(integer = 12, fraction = 0)
        BigDecimal feePerExtra5a,
        @NotNull
        @DecimalMin("0.0")
        @DecimalMax("100.0")
        @Digits(integer = 3, fraction = 1)
        BigDecimal ruralUpliftPct
) {
}
