package org.example.ishtirak.common.tariff;

import java.math.BigDecimal;
import java.time.YearMonth;

/**
 * One monthly tariff, returned by the /api/tariffs endpoints (response). Amounts are whole LBP.
 *
 * @param id             id of the tariff
 * @param billingMonth   the month the tariff applies to (yyyy-MM)
 * @param pricePerKwh    price of one kWh
 * @param fee5a          monthly fixed fee for 5 A
 * @param fee10a         monthly fixed fee for 10 A
 * @param feePerExtra5a  fee added for every 5 A above 10 A
 * @param ruralUpliftPct extra percent on the energy charge in rural zones
 * @param locked         true once the month has a non-voided invoice: the tariff can no longer change
 */
public record TariffResponse(
        Integer id,
        YearMonth billingMonth,
        BigDecimal pricePerKwh,
        BigDecimal fee5a,
        BigDecimal fee10a,
        BigDecimal feePerExtra5a,
        BigDecimal ruralUpliftPct,
        boolean locked
) {
}
