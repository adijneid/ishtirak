package org.example.ishtirak.server.zone;

import io.grpc.stub.StreamObserver;
import org.example.ishtirak.common.zone.ZoneResponse;
import org.example.ishtirak.grpc.zone.ListZonesReply;
import org.example.ishtirak.grpc.zone.ListZonesRequest;
import org.example.ishtirak.grpc.zone.ZoneItem;
import org.example.ishtirak.grpc.zone.ZoneServiceGrpc;
import org.springframework.grpc.server.service.GrpcService;

/**
 * gRPC endpoint for listing zones (zone.proto). It calls the same ZoneService as ZoneController and,
 * like GET /api/zones, is open to every logged-in user.
 */
@GrpcService
public class ZoneGrpcService extends ZoneServiceGrpc.ZoneServiceImplBase {
    private final ZoneService zoneService;

    /**
     * Creates the gRPC service.
     *
     * @param zoneService business rules for zones
     */
    public ZoneGrpcService(ZoneService zoneService) {
        this.zoneService = zoneService;
    }

    /**
     * Unary ListZones: all zones ordered by name, with their subscriber counts.
     *
     * @param request          the empty request message
     * @param responseObserver receives the single reply, then the completion signal
     */
    @Override
    public void listZones(ListZonesRequest request, StreamObserver<ListZonesReply> responseObserver) {
        ListZonesReply.Builder reply = ListZonesReply.newBuilder();
        for (ZoneResponse zone : zoneService.findAll()) {
            reply.addZones(ZoneItem.newBuilder()
                    .setId(zone.id())
                    .setName(zone.name())
                    .setIsRural(zone.isRural())
                    .setSubscriberCount(zone.subscriberCount()));
        }
        responseObserver.onNext(reply.build());
        responseObserver.onCompleted();
    }
}
