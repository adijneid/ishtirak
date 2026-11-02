/**
 * Shared module used by both the server and the JavaFX client: the request/response DTO records and
 * the enums, so both sides agree on the JSON contract of the REST API.
 */
module org.example.ishtirak.common {
    requires static jakarta.validation;

    exports org.example.ishtirak.common.dto;
    exports org.example.ishtirak.common.model;

    // Jackson reads/creates the records by reflection
    opens org.example.ishtirak.common.dto;
}
