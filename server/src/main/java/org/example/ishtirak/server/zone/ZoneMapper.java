package org.example.ishtirak.server.zone;

import org.example.ishtirak.common.zone.ZoneRequest;
import org.example.ishtirak.common.zone.ZoneResponse;
import org.springframework.stereotype.Component;

/**
 * Converts between the Zone entity and the zone DTOs of the common module. Used by ZoneService;
 * a missing isRural is treated as false.
 */
@Component
public class ZoneMapper {
    /**
     * Builds a new, unsaved zone from a request.
     *
     * @param request name and rural flag of the zone
     * @return the new entity, without an id
     */
    public Zone toEntity(ZoneRequest request) {
        Zone zone = new Zone();
        updateEntity(zone, request);
        return zone;
    }

    /**
     * Copies the trimmed name and the rural flag of a request into a zone.
     *
     * @param zone    the entity to change
     * @param request the new values
     */
    public void updateEntity(Zone zone, ZoneRequest request) {
        zone.setName(request.name().trim());
        zone.setRural(Boolean.TRUE.equals(request.isRural()));
    }

    /**
     * Builds the DTO of a zone.
     *
     * @param zone            the entity to convert
     * @param subscriberCount number of subscribers in the zone
     * @return the zone as sent to the client
     */
    public ZoneResponse toResponse(Zone zone, long subscriberCount) {
        return new ZoneResponse(zone.getId(), zone.getName(), zone.isRural(), subscriberCount);
    }
}
