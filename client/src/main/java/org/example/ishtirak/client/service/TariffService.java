package org.example.ishtirak.client.service;

import org.example.ishtirak.client.api.ApiClient;
import org.example.ishtirak.client.api.ApiException;
import org.example.ishtirak.client.api.GrpcClient;
import org.example.ishtirak.common.tariff.TariffRequest;
import org.example.ishtirak.common.tariff.TariffResponse;

import java.util.List;

/** Monthly tariffs (administrator only): the list comes over gRPC, changes go over REST. */
public class TariffService {
    private final ApiClient rest;
    private final GrpcClient grpc;

    /**
     * Creates the service. Called once, by {@link Services}.
     *
     * @param rest REST client used for the changes
     * @param grpc gRPC client used for the list
     */
    public TariffService(ApiClient rest, GrpcClient grpc) {
        this.rest = rest;
        this.grpc = grpc;
    }

    /**
     * Loads the tariffs over gRPC.
     *
     * @return all monthly tariffs, newest first
     * @throws ApiException if the server refuses the call or cannot be reached
     */
    public List<TariffResponse> list() {
        return grpc.getTariffs();
    }

    /**
     * Creates a tariff or changes an existing one.
     *
     * @param id      tariff to change, or null to create a new one
     * @param request the values of the form
     * @return the saved tariff
     * @throws ApiException 400 VALIDATION_ERROR, 404 NOT_FOUND, 409 DUPLICATE_MONTH / TARIFF_LOCKED,
     *                      or the server cannot be reached
     */
    public TariffResponse save(Integer id, TariffRequest request) {
        return id == null ? rest.createTariff(request) : rest.updateTariff(id, request);
    }
}
