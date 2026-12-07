package org.example.ishtirak.server.event;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

/** Spring Data repository for AuditEvent (audit_event table), used by AuditService only. */
public interface AuditEventRepository extends JpaRepository<AuditEvent, Long> {

    /**
     * Tells whether an event was already stored.
     *
     * @param eventId identity of the event given by the producer
     * @return true if a row with this event id exists
     */
    boolean existsByEventId(UUID eventId);

    /**
     * Reads one page of the events of one kind.
     *
     * @param eventType name of the kind of event, e.g. PAYMENT_RECORDED
     * @param pageable  page number, page size and order
     * @return the page of matching events
     */
    Page<AuditEvent> findByEventType(String eventType, Pageable pageable);
}
