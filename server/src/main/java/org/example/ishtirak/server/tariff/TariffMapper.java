package org.example.ishtirak.server.tariff;

import org.example.ishtirak.common.tariff.TariffRequest;
import org.example.ishtirak.common.tariff.TariffResponse;
import org.example.ishtirak.server.billing.BillingCalculator;
import org.springframework.stereotype.Component;

import java.time.YearMonth;

/**
 * Converts between the TariffMonth entity and the tariff DTOs of the common module, and builds the
 * BillingCalculator.Rates for the billing run. A yyyy-MM month is stored as its first day.
 */
@Component
public class TariffMapper {
    /**
     * Builds a new, unsaved tariff from a request.
     *
     * @param request month and prices of the tariff
     * @return the new entity, without an id
     */
    public TariffMonth toEntity(TariffRequest request) {
        TariffMonth tariff = new TariffMonth();
        updateEntity(tariff, request);
        return tariff;
    }

    /**
     * Copies the month (as its first day) and the prices of a request into a tariff.
     *
     * @param tariff  the entity to change
     * @param request the new values
     */
    public void updateEntity(TariffMonth tariff, TariffRequest request) {
        tariff.setBillingMonth(request.billingMonth().atDay(1));
        tariff.setPricePerKwh(request.pricePerKwh());
        tariff.setFee5a(request.fee5a());
        tariff.setFee10a(request.fee10a());
        tariff.setFeePerExtra5a(request.feePerExtra5a());
        tariff.setRuralUpliftPct(request.ruralUpliftPct());
    }

    /**
     * Builds the DTO of a tariff.
     *
     * @param tariff the entity to convert
     * @param locked true if the month is already invoiced, so the tariff can no longer change
     * @return the tariff as sent to the client
     */
    public TariffResponse toResponse(TariffMonth tariff, boolean locked) {
        return new TariffResponse(
                tariff.getId(),
                YearMonth.from(tariff.getBillingMonth()),
                tariff.getPricePerKwh(),
                tariff.getFee5a(),
                tariff.getFee10a(),
                tariff.getFeePerExtra5a(),
                tariff.getRuralUpliftPct(),
                locked
        );
    }

    /**
     * Extracts the prices of a tariff for the billing calculation.
     *
     * @param tariff the tariff of the month being billed
     * @return its prices as BillingCalculator.Rates
     */
    public BillingCalculator.Rates toRates(TariffMonth tariff) {
        return new BillingCalculator.Rates(
                tariff.getPricePerKwh(),
                tariff.getFee5a(),
                tariff.getFee10a(),
                tariff.getFeePerExtra5a(),
                tariff.getRuralUpliftPct()
        );
    }
}
