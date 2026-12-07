package org.example.ishtirak.server.event;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * JPA entity for the audit_event table: one domain event as the audit consumer received it from
 * Kafka. Rows are only inserted, never changed.
 */
@Entity
@Table(name = "audit_event")
@Getter
@Setter
public class AuditEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "audit_id")
    private Long id;

    /** Identity given by the producer; unique, so a redelivered event is stored once. */
    @Column(name = "event_id", nullable = false, unique = true, updatable = false)
    private UUID eventId;

    @Column(name = "event_type", nullable = false, length = 40, updatable = false)
    private String eventType;

    @Column(nullable = false, length = 80, updatable = false)
    private String topic;

    @Column(name = "actor_id", nullable = false, updatable = false)
    private Integer actorId;

    /** Username of the user who did the action, as it was at that moment. */
    @Column(nullable = false, length = 40, updatable = false)
    private String actor;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private LocalDateTime occurredAt;

    @Column(name = "received_at", nullable = false, updatable = false)
    private LocalDateTime receivedAt;

    /** The data of the event as JSON text. */
    @Column(nullable = false, columnDefinition = "TEXT", updatable = false)
    private String payload;
}
