package org.example.ishtirak.server.event;

/** The domain events of the application, each with the Kafka topic it is published to. */
public enum DomainEventType {
    /** A full or partial payment was recorded on an invoice. */
    PAYMENT_RECORDED("ishtirak.payment-recorded"),
    /** An invoice was voided by the administrator. */
    INVOICE_VOIDED("ishtirak.invoice-voided"),
    /** A monthly billing run finished and its invoices are committed. */
    BILLING_RUN_COMPLETED("ishtirak.billing-run-completed");

    private final String topic;

    /**
     * Creates the constant.
     *
     * @param topic name of the Kafka topic of this kind of event
     */
    DomainEventType(String topic) {
        this.topic = topic;
    }

    /**
     * Gives the topic of this kind of event.
     *
     * @return name of the Kafka topic
     */
    public String topic() {
        return topic;
    }
}
