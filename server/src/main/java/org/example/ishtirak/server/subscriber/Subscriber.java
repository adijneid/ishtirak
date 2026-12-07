package org.example.ishtirak.server.subscriber;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.example.ishtirak.server.zone.Zone;
import org.example.ishtirak.common.subscriber.SubscriberStatus;

import java.time.LocalDateTime;

/**
 * JPA entity for the subscriber table: a household or shop buying generator power.
 * It belongs to one zone and can have several subscriptions (meters) over time.
 */
@Entity
@Table(name = "subscriber")
@Getter
@Setter
public class Subscriber {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "subscriber_id")
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "zone_id", nullable = false)
    private Zone zone;

    @Column(name = "full_name", nullable = false, length = 80)
    private String fullName;

    /** Unique among subscribers (constraint uq_subscriber_phone). */
    @Column(nullable = false, unique = true, length = 20)
    private String phone;

    /** Optional, may be null. */
    @Column(length = 150)
    private String address;

    /** A CLOSED subscriber is kept for its history, never deleted. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private SubscriberStatus status = SubscriberStatus.ACTIVE;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    /** Optimistic-lock counter: an update based on a stale copy of the row fails instead of overwriting. */
    @Version
    @Column(nullable = false)
    private long version;
}
