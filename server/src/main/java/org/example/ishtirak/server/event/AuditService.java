package org.example.ishtirak.server.event;

import org.example.ishtirak.common.audit.AuditEventResponse;
import org.example.ishtirak.common.dto.PageResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;

/**
 * Stores the domain events received from Kafka in the audit trail. Called by AuditConsumer
 * (writing) and AuditController (reading); uses AuditEventRepository.
 */
@Service
public class AuditService {
    /** Largest page a client may ask for. */
    private static final int MAX_PAGE_SIZE = 100;

    private final AuditEventRepository repository;
    private final JsonMapper json;
    private final AuditMapper mapper;

    /**
     * Creates the service.
     *
     * @param repository access to the audit_event table
     * @param json       the JSON mapper of the application
     * @param mapper     converts stored events into response DTOs
     */
    public AuditService(AuditEventRepository repository, JsonMapper json, AuditMapper mapper) {
        this.repository = repository;
        this.json = json;
        this.mapper = mapper;
    }

    /**
     * Reads one page of the audit trail, newest event first.
     *
     * @param type kind of event to show, or null for all kinds
     * @param page page number, starting at 0; a negative number is read as 0
     * @param size lines per page; kept between 1 and 100
     * @return the page with its position in the whole trail
     */
    @Transactional(readOnly = true)
    public PageResponse<AuditEventResponse> findAll(DomainEventType type, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), MAX_PAGE_SIZE),
                Sort.by(Sort.Direction.DESC, "occurredAt", "id"));
        Page<AuditEvent> result = type == null ? repository.findAll(pageable)
                : repository.findByEventType(type.name(), pageable);
        return new PageResponse<>(result.getContent().stream().map(mapper::toResponse).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    /**
     * Stores one received event. Idempotent: Kafka delivers at least once, so an event whose id is
     * already stored is ignored (the unique constraint on event_id is the last guard).
     *
     * @param topic   topic the message came from
     * @param message the message value: a DomainEvent as JSON
     * @return true if the event was stored, false if it was already there
     * @throws tools.jackson.core.JacksonException if the message is not a DomainEvent in JSON
     */
    @Transactional
    public boolean record(String topic, String message) {
        DomainEvent event = json.readValue(message, DomainEvent.class);
        if (repository.existsByEventId(event.eventId())) {
            return false;
        }
        AuditEvent row = new AuditEvent();
        row.setEventId(event.eventId());
        row.setEventType(event.type().name());
        row.setTopic(topic);
        row.setActorId(event.actorId());
        row.setActor(event.actor());
        row.setOccurredAt(event.occurredAt());
        row.setReceivedAt(LocalDateTime.now());
        row.setPayload(json.writeValueAsString(event.data()));
        repository.save(row);
        return true;
    }
}
