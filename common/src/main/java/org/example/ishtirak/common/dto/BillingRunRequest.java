package org.example.ishtirak.common.dto;

import jakarta.validation.constraints.NotNull;

import java.time.YearMonth;

/**
 * Body of POST /api/billing/runs (request): the month to bill.
 *
 * @param month billing month, JSON format yyyy-MM (e.g. "2026-10")
 */
public record BillingRunRequest(
        @NotNull
        YearMonth month
) {
}
