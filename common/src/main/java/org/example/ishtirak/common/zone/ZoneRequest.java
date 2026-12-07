package org.example.ishtirak.common.zone;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Body of POST /api/zones and PUT /api/zones/{id} (request).
 *
 * @param name    unique zone name (case-insensitive)
 * @param isRural true for a rural zone (the rural uplift applies); null is treated as false
 */
public record ZoneRequest(
        @NotBlank
        @Size(max = 60)
        String name,
        Boolean isRural
) {
}
