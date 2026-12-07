-- Audit trail filled by the Kafka consumer (AuditConsumer): one row per domain event received.
-- The producer and the consumer only share the topic, so this table is written by nobody else.

CREATE TABLE audit_event (
    audit_id    BIGSERIAL    PRIMARY KEY,
    event_id    UUID         NOT NULL,                 -- identity given by the producer
    event_type  VARCHAR(40)  NOT NULL,
    topic       VARCHAR(80)  NOT NULL,
    actor_id    INT          NOT NULL REFERENCES app_user (user_id),
    actor       VARCHAR(40)  NOT NULL,                 -- username when the event happened
    occurred_at TIMESTAMP    NOT NULL,                 -- when the action was done
    received_at TIMESTAMP    NOT NULL DEFAULT now(),   -- when the consumer stored it
    payload     TEXT         NOT NULL,                 -- the event data as JSON
    -- Kafka delivers at least once: a redelivered event must not be stored twice
    CONSTRAINT uq_audit_event_event_id UNIQUE (event_id),
    CONSTRAINT ck_audit_event_type CHECK (event_type IN ('PAYMENT_RECORDED', 'INVOICE_VOIDED', 'BILLING_RUN_COMPLETED')),
    CONSTRAINT ck_audit_event_times CHECK (received_at >= occurred_at - INTERVAL '5 minutes')
);

CREATE INDEX ix_audit_event_occurred_at ON audit_event (occurred_at);
CREATE INDEX ix_audit_event_actor ON audit_event (actor_id);
