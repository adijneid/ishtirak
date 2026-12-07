package org.example.ishtirak.server.event;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * Something that happened in the business and that other parts of the system may want to know:
 * a payment was recorded, an invoice was voided, a billing run finished. It is the message published
 * to Kafka (as JSON) and stored by the audit consumer.
 *
 * @param eventId    unique id of the event, given when it is created; lets a consumer recognise a
 *                   message that Kafka delivers twice
 * @param type       what happened; also decides the topic
 * @param occurredAt when the action was done
 * @param actorId    id of the user who did it
 * @param actor      username of that user
 * @param data       the facts of the event (ids, amounts), by name
 */
public record DomainEvent(
        UUID eventId,
        DomainEventType type,
        LocalDateTime occurredAt,
        Integer actorId,
        String actor,
        Map<String, Object> data
) {
}
