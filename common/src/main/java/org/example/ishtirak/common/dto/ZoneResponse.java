package org.example.ishtirak.common.dto;

/**
 * One zone, returned by GET /api/zones, POST /api/zones and PUT /api/zones/{id} (response).
 *
 * @param isRural         true if the rural uplift applies
 * @param subscriberCount number of subscribers in the zone
 */
public record ZoneResponse(
        Integer id,
        String name,
        boolean isRural,
        long subscriberCount
) {
}
