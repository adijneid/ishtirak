package org.example.ishtirak.common.audit;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * One line of the audit trail, returned by GET /api/audit (response): a domain event that the audit
 * consumer received from Kafka and stored.
 *
 * @param id         id of the audit line
 * @param type       what happened: PAYMENT_RECORDED, INVOICE_VOIDED or BILLING_RUN_COMPLETED
 * @param actor      username of the user who did the action
 * @param occurredAt when the action was done
 * @param receivedAt when the audit consumer stored the event
 * @param data       the facts of the event by name (ids, amounts in LBP, month as yyyy-MM, reason)
 */
public record AuditEventResponse(
        Long id,
        String type,
        String actor,
        LocalDateTime occurredAt,
        LocalDateTime receivedAt,
        Map<String, Object> data
) {
}
