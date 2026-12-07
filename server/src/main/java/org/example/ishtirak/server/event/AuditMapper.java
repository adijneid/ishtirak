package org.example.ishtirak.server.event;

import org.example.ishtirak.common.audit.AuditEventResponse;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;

/** Converts AuditEvent entities into response DTOs, so the entity never leaves the server. */
@Component
public class AuditMapper {
    private static final TypeReference<Map<String, Object>> DATA = new TypeReference<>() { };

    private final JsonMapper json;

    /**
     * Creates the mapper.
     *
     * @param json the JSON mapper of the application, used to read the stored payload
     */
    public AuditMapper(JsonMapper json) {
        this.json = json;
    }

    /**
     * Builds the response of one audit line; the JSON payload becomes a map of the event's facts.
     *
     * @param event the stored event
     * @return the line as sent to the client
     * @throws tools.jackson.core.JacksonException if the stored payload is not a JSON object
     */
    public AuditEventResponse toResponse(AuditEvent event) {
        return new AuditEventResponse(event.getId(), event.getEventType(), event.getActor(),
                event.getOccurredAt(), event.getReceivedAt(), json.readValue(event.getPayload(), DATA));
    }
}
