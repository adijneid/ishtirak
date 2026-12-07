package org.example.ishtirak.server.event;

import org.example.ishtirak.server.exception.UnauthorizedException;
import org.example.ishtirak.server.security.CurrentUser;
import org.example.ishtirak.server.security.SessionUser;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.UUID;

/**
 * What the business services use to announce a domain event. They do not know Kafka: the event is
 * handed to Spring's application events, and KafkaEventPublisher (when Kafka is enabled) sends it
 * after the transaction has committed. With Kafka disabled nobody listens and the event is dropped.
 */
@Component
public class DomainEvents {
    private final ApplicationEventPublisher publisher;

    /**
     * Creates the component.
     *
     * @param publisher Spring's application event publisher
     */
    public DomainEvents(ApplicationEventPublisher publisher) {
        this.publisher = publisher;
    }

    /**
     * Announces that something happened, in the name of the user who makes the current call.
     * Call it inside the transaction of the action: the event is only sent if that transaction commits.
     *
     * @param type what happened
     * @param data the facts of the event (ids, amounts), by name
     * @throws UnauthorizedException 401 UNAUTHORIZED if the call is not authenticated
     */
    public void publish(DomainEventType type, Map<String, Object> data) {
        SessionUser user = CurrentUser.get();
        publisher.publishEvent(new DomainEvent(UUID.randomUUID(), type, LocalDateTime.now(),
                user.id(), user.username(), data));
    }
}
