package org.example.ishtirak.server.zone;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** JPA entity for the zone table: an area of the network. Every subscriber belongs to one zone. */
@Entity
@Table(name = "zone")
@Getter
@Setter
public class Zone {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "zone_id")
    private Integer id;

    @Column(nullable = false, unique = true, length = 60)
    private String name;

    /** Rural zones pay the tariff's rural uplift percentage on top of the energy charge. */
    @Column(name = "is_rural", nullable = false)
    private boolean rural = false;

    /** Optimistic-lock counter: an update based on a stale copy of the row fails instead of overwriting. */
    @Version
    @Column(nullable = false)
    private long version;
}
