package org.example.ishtirak.server.event;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * The Kafka consumer: an audit service that listens to every domain-event topic in its own consumer
 * group (ishtirak-audit) and persists what it receives. It is separate from the producer: the two
 * only share the topics, so this class could run in another process without any change, and it reads
 * on Kafka's listener threads, never on a request thread. Only active with ishtirak.kafka.enabled=true.
 */
@Component
@ConditionalOnProperty(name = "ishtirak.kafka.enabled", havingValue = "true")
public class AuditConsumer {
    private static final Logger log = LoggerFactory.getLogger(AuditConsumer.class);

    private final AuditService auditService;

    /**
     * Creates the consumer.
     *
     * @param auditService stores the received events
     */
    public AuditConsumer(AuditService auditService) {
        this.auditService = auditService;
    }

    /**
     * Called by Spring for Apache Kafka for every message of the three topics. If it throws, the
     * message is not acknowledged and Kafka's error handler retries it.
     *
     * @param record the received record: key = event id, value = the DomainEvent as JSON
     * @throws tools.jackson.core.JacksonException if the value is not a DomainEvent in JSON
     */
    @KafkaListener(groupId = "ishtirak-audit",
            topics = {"ishtirak.payment-recorded", "ishtirak.invoice-voided", "ishtirak.billing-run-completed"})
    public void onEvent(ConsumerRecord<String, String> record) {
        boolean stored = auditService.record(record.topic(), record.value());
        log.info("Audit: {} event {} from {} (offset {})", stored ? "stored" : "already had",
                record.key(), record.topic(), record.offset());
    }
}
