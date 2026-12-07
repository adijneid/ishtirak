package org.example.ishtirak.server.event;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;

import java.util.Arrays;

/**
 * Kafka set-up, only active with ishtirak.kafka.enabled=true: turns on the {@code @KafkaListener}
 * of the audit consumer and creates the topics at start-up if the broker does not have them yet.
 * The connection itself (bootstrap servers, serializers, consumer group) comes from the
 * spring.kafka.* properties.
 */
@Configuration
@EnableKafka
@ConditionalOnProperty(name = "ishtirak.kafka.enabled", havingValue = "true")
public class KafkaConfig {

    /**
     * Declares one topic per kind of domain event: a single partition, so the events of a kind keep
     * their order, and one replica, because the development broker is a single node.
     *
     * @return the topics that Spring's KafkaAdmin creates when they are missing
     */
    @Bean
    public KafkaAdmin.NewTopics domainEventTopics() {
        return new KafkaAdmin.NewTopics(Arrays.stream(DomainEventType.values())
                .map(type -> TopicBuilder.name(type.topic()).partitions(1).replicas(1).build())
                .toArray(NewTopic[]::new));
    }
}
