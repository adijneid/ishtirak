package org.example.ishtirak.server.tariff;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * JPA entity for the tariff_month table: the ministry prices of one billing month, in whole LBP.
 * Used by BillingCalculator through TariffMapper.toRates.
 */
@Entity
@Table(name = "tariff_month")
@Getter
@Setter
public class TariffMonth {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "tariff_id")
    private Integer id;

    /** Always the first day of the month. */
    @Column(name = "billing_month", nullable = false, unique = true)
    private LocalDate billingMonth;

    @Column(name = "price_per_kwh", nullable = false, precision = 12, scale = 0)
    private BigDecimal pricePerKwh;

    @Column(name = "fee_5a", nullable = false, precision = 12, scale = 0)
    private BigDecimal fee5a;

    @Column(name = "fee_10a", nullable = false, precision = 12, scale = 0)
    private BigDecimal fee10a;

    @Column(name = "fee_per_extra_5a", nullable = false, precision = 12, scale = 0)
    private BigDecimal feePerExtra5a;

    /** Extra percent on the energy charge in rural zones (default 10.0). */
    @Column(name = "rural_uplift_pct", nullable = false, precision = 4, scale = 1)
    private BigDecimal ruralUpliftPct = new BigDecimal("10.0");

    /** Optimistic-lock counter: an update based on a stale copy of the row fails instead of overwriting. */
    @Version
    @Column(nullable = false)
    private long version;
}
