package org.example.ishtirak.server.tariff;

import io.grpc.stub.StreamObserver;
import org.example.ishtirak.common.tariff.TariffResponse;
import org.example.ishtirak.grpc.tariff.ListTariffsReply;
import org.example.ishtirak.grpc.tariff.ListTariffsRequest;
import org.example.ishtirak.grpc.tariff.TariffItem;
import org.example.ishtirak.grpc.tariff.TariffServiceGrpc;
import org.springframework.grpc.server.service.GrpcService;
import org.springframework.security.access.prepost.PreAuthorize;

/**
 * gRPC endpoint for listing the monthly tariffs (tariff.proto). It calls the same TariffService as
 * TariffController and, like GET /api/tariffs, is reserved for the administrator.
 */
@GrpcService
@PreAuthorize("hasRole('ADMIN')")
public class TariffGrpcService extends TariffServiceGrpc.TariffServiceImplBase {
    private final TariffService tariffService;

    /**
     * Creates the gRPC service.
     *
     * @param tariffService business rules for the monthly tariffs
     */
    public TariffGrpcService(TariffService tariffService) {
        this.tariffService = tariffService;
    }

    /**
     * Unary ListTariffs: all monthly tariffs, newest first.
     *
     * @param request          the empty request message
     * @param responseObserver receives the single reply, then the completion signal
     */
    @Override
    public void listTariffs(ListTariffsRequest request, StreamObserver<ListTariffsReply> responseObserver) {
        ListTariffsReply.Builder reply = ListTariffsReply.newBuilder();
        for (TariffResponse tariff : tariffService.findAll()) {
            reply.addTariffs(TariffItem.newBuilder()
                    .setId(tariff.id())
                    .setBillingMonth(tariff.billingMonth().toString())
                    .setPricePerKwh(tariff.pricePerKwh().toPlainString())
                    .setFee5A(tariff.fee5a().toPlainString())
                    .setFee10A(tariff.fee10a().toPlainString())
                    .setFeePerExtra5A(tariff.feePerExtra5a().toPlainString())
                    .setRuralUpliftPct(tariff.ruralUpliftPct().toPlainString())
                    .setLocked(tariff.locked()));
        }
        responseObserver.onNext(reply.build());
        responseObserver.onCompleted();
    }
}
