package org.example.ishtirak.server.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.json.JsonMapper;

/**
 * The Kafka producer: publishes every domain event to the topic of its type, as JSON.
 * <p>
 * It runs AFTER_COMMIT, so an event is never published for a payment or an invoice that was rolled
 * back. The send is asynchronous and its failure is only logged: the business action is already
 * committed and must not fail because the broker is down. Only active with ishtirak.kafka.enabled=true.
 */
@Component
@ConditionalOnProperty(name = "ishtirak.kafka.enabled", havingValue = "true")
public class KafkaEventPublisher {
    private static final Logger log = LoggerFactory.getLogger(KafkaEventPublisher.class);

    private final KafkaTemplate<String, String> kafka;
    private final JsonMapper json;

    /**
     * Creates the producer.
     *
     * @param kafka Spring's Kafka template (String key and String value)
     * @param json  the JSON mapper of the application
     */
    public KafkaEventPublisher(KafkaTemplate<String, String> kafka, JsonMapper json) {
        this.kafka = kafka;
        this.json = json;
    }

    /**
     * Sends a domain event once the transaction that produced it has committed. The event id is the
     * key of the record.
     *
     * @param event the event to publish
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void publish(DomainEvent event) {
        try {
            kafka.send(event.type().topic(), event.eventId().toString(), json.writeValueAsString(event))
                    .whenComplete((result, error) -> {
                        if (error != null) {
                            log.error("Domain event {} {} was not published", event.type(), event.eventId(), error);
                        }
                    });
        } catch (RuntimeException e) {
            // e.g. the broker cannot be reached: the action itself is committed and stays valid
            log.error("Domain event {} {} was not published", event.type(), event.eventId(), e);
        }
    }
}
