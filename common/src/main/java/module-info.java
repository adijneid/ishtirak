/**
 * Shared module used by both the server and the JavaFX client: the request/response DTO records and
 * the enums, so both sides agree on the JSON contract of the REST API, plus the gRPC messages and stubs
 * generated from the .proto files. One package per feature,
 * mirroring the feature packages of the server; {@code dto} holds the cross-feature records.
 */
module org.example.ishtirak.common {
    requires static jakarta.validation;

    // gRPC: the classes generated from src/main/proto use these libraries in their public API
    requires transitive com.google.protobuf;
    requires transitive io.grpc;
    requires transitive io.grpc.stub;
    requires transitive io.grpc.protobuf;
    requires com.google.common;

    exports org.example.ishtirak.common.dto;
    exports org.example.ishtirak.common.auth;
    exports org.example.ishtirak.common.user;
    exports org.example.ishtirak.common.zone;
    exports org.example.ishtirak.common.subscriber;
    exports org.example.ishtirak.common.subscription;
    exports org.example.ishtirak.common.tariff;
    exports org.example.ishtirak.common.reading;
    exports org.example.ishtirak.common.billing;
    exports org.example.ishtirak.common.invoice;
    exports org.example.ishtirak.common.payment;
    exports org.example.ishtirak.common.report;
    exports org.example.ishtirak.common.audit;

    // generated gRPC messages and stubs (one package per .proto file)
    exports org.example.ishtirak.grpc.report;
    exports org.example.ishtirak.grpc.billing;
    exports org.example.ishtirak.grpc.zone;
    exports org.example.ishtirak.grpc.tariff;
    exports org.example.ishtirak.grpc.payment;
    exports org.example.ishtirak.grpc.user;

    // Jackson reads/creates the records by reflection
    opens org.example.ishtirak.common.dto;
    opens org.example.ishtirak.common.auth;
    opens org.example.ishtirak.common.user;
    opens org.example.ishtirak.common.zone;
    opens org.example.ishtirak.common.subscriber;
    opens org.example.ishtirak.common.subscription;
    opens org.example.ishtirak.common.tariff;
    opens org.example.ishtirak.common.reading;
    opens org.example.ishtirak.common.billing;
    opens org.example.ishtirak.common.invoice;
    opens org.example.ishtirak.common.payment;
    opens org.example.ishtirak.common.report;
    opens org.example.ishtirak.common.audit;
}
