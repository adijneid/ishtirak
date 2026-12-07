package org.example.ishtirak.server.billing;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * The ministry billing formula (proposal, section 3) in ONE pure class.
 *
 * consumption = current reading - previous reading (or initial_reading for the first month)
 * amount_due  = consumption x price_per_kwh x (1 + uplift/100 if the zone is rural) + fixedFee
 * fixedFee(5 A) = fee_5a, fixedFee(10 A) = fee_10a,
 * fixedFee(A > 10) = fee_10a + ((A - 10) / 5) x fee_per_extra_5a
 *
 * No database, no Spring: it only does arithmetic, so it is unit-tested in isolation.
 * Amounts are LBP and rounded once, at the end, to whole pounds (HALF_UP).
 */
public class BillingCalculator {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    /**
     * The tariff values the formula needs (taken from tariff_month).
     *
     * @param pricePerKwh    price of one kWh in LBP
     * @param fee5a          monthly fixed fee of a 5 A subscription in LBP
     * @param fee10a         monthly fixed fee of a 10 A subscription in LBP
     * @param feePerExtra5a  fee added for every 5 A above 10 A in LBP
     * @param ruralUpliftPct percentage added to the energy charge in rural zones
     */
    public record Rates(BigDecimal pricePerKwh,
                        BigDecimal fee5a,
                        BigDecimal fee10a,
                        BigDecimal feePerExtra5a,
                        BigDecimal ruralUpliftPct) {
    }

    /**
     * Full breakdown of one bill.
     *
     * @param consumptionKwh kWh used in the month
     * @param energyCharge   charge for the consumption in LBP, not rounded
     * @param fixedFee       monthly fixed fee of the amperage in LBP
     * @param amountDue      energy charge plus fixed fee, rounded to whole LBP
     */
    public record Result(BigDecimal consumptionKwh,
                         BigDecimal energyCharge,
                         BigDecimal fixedFee,
                         BigDecimal amountDue) {
    }

    /**
     * kWh used: current - previous.
     *
     * @param previousReading meter value of the previous month (or the initial reading), in kWh
     * @param currentReading  meter value of the billed month, in kWh
     * @return the consumption in kWh, never negative
     * @throws IllegalArgumentException if a reading is missing (null) or the current one is lower than
     *         the previous one
     */
    public BigDecimal consumption(BigDecimal previousReading, BigDecimal currentReading) {
        if (previousReading == null || currentReading == null) {
            throw new IllegalArgumentException("Both readings are required");
        }
        if (currentReading.compareTo(previousReading) < 0) {
            throw new IllegalArgumentException("Current reading is below the previous reading");
        }
        return currentReading.subtract(previousReading);
    }

    /**
     * Monthly fixed fee in LBP for the amperage (5 to 60 A, multiple of 5).
     *
     * @param amperage subscribed amperage in amperes
     * @param rates    tariff values of the month
     * @return the fixed fee in LBP
     * @throws IllegalArgumentException if the amperage is not a multiple of 5 between 5 and 60
     */
    public BigDecimal fixedFee(int amperage, Rates rates) {
        if (amperage < 5 || amperage > 60 || amperage % 5 != 0) {
            throw new IllegalArgumentException("Amperage must be a multiple of 5 between 5 and 60: " + amperage);
        }
        if (amperage == 5) {
            return rates.fee5a();
        }
        if (amperage == 10) {
            return rates.fee10a();
        }
        int extraSteps = (amperage - 10) / 5;
        return rates.fee10a().add(rates.feePerExtra5a().multiply(BigDecimal.valueOf(extraSteps)));
    }

    /**
     * consumption x price per kWh, plus the rural uplift in rural zones. Not rounded yet.
     *
     * @param consumptionKwh kWh used in the month
     * @param rural          true if the subscriber's zone is rural
     * @param rates          tariff values of the month
     * @return the energy charge in LBP, not rounded
     */
    public BigDecimal energyCharge(BigDecimal consumptionKwh, boolean rural, Rates rates) {
        BigDecimal charge = consumptionKwh.multiply(rates.pricePerKwh());
        if (rural) {
            BigDecimal factor = BigDecimal.ONE.add(rates.ruralUpliftPct().divide(HUNDRED));
            charge = charge.multiply(factor);
        }
        return charge;
    }

    /**
     * The full bill: energy charge + fixed fee, rounded once to whole LBP (HALF_UP).
     *
     * @param previousReading meter value of the previous month (or the initial reading), in kWh
     * @param currentReading  meter value of the billed month, in kWh
     * @param amperage        subscribed amperage in amperes
     * @param rural           true if the subscriber's zone is rural
     * @param rates           tariff values of the month
     * @return the consumption, the energy charge, the fixed fee and the amount due
     * @throws IllegalArgumentException if a reading is missing, the current reading is lower than the
     *         previous one, or the amperage is not a multiple of 5 between 5 and 60
     */
    public Result calculate(BigDecimal previousReading, BigDecimal currentReading,
                            int amperage, boolean rural, Rates rates) {
        BigDecimal consumption = consumption(previousReading, currentReading);
        BigDecimal energy = energyCharge(consumption, rural, rates);
        BigDecimal fee = fixedFee(amperage, rates);
        BigDecimal amountDue = energy.add(fee).setScale(0, RoundingMode.HALF_UP);
        return new Result(consumption, energy, fee, amountDue);
    }
}
