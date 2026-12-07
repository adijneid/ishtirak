package org.example.ishtirak.client.service;

import org.example.ishtirak.client.api.ApiClient;
import org.example.ishtirak.client.api.ApiException;
import org.example.ishtirak.client.api.GrpcClient;
import org.example.ishtirak.common.zone.ZoneRequest;
import org.example.ishtirak.common.zone.ZoneResponse;

import java.util.List;

/** Zones: the list comes over gRPC, changes (administrator only) go over REST. */
public class ZoneService {
    private final ApiClient rest;
    private final GrpcClient grpc;

    /**
     * Creates the service. Called once, by {@link Services}.
     *
     * @param rest REST client used for the changes
     * @param grpc gRPC client used for the list
     */
    public ZoneService(ApiClient rest, GrpcClient grpc) {
        this.rest = rest;
        this.grpc = grpc;
    }

    /**
     * Loads the zones over gRPC.
     *
     * @return all zones ordered by name, with their subscriber counts
     * @throws ApiException if the server refuses the call or cannot be reached
     */
    public List<ZoneResponse> list() {
        return grpc.getZones();
    }

    /**
     * Creates a zone or changes an existing one.
     *
     * @param id    zone to change, or null to create a new one
     * @param name  name of the zone
     * @param rural true if the rural uplift applies to it
     * @return the saved zone
     * @throws ApiException 400 VALIDATION_ERROR, 404 NOT_FOUND, 409 DUPLICATE_NAME, or the server cannot be reached
     */
    public ZoneResponse save(Integer id, String name, boolean rural) {
        ZoneRequest request = new ZoneRequest(name, rural);
        return id == null ? rest.createZone(request) : rest.updateZone(id, request);
    }

    /**
     * Deletes a zone that has no subscribers.
     *
     * @param id zone to delete
     * @throws ApiException 404 NOT_FOUND, 409 ZONE_IN_USE, or the server cannot be reached
     */
    public void delete(int id) {
        rest.deleteZone(id);
    }
}
