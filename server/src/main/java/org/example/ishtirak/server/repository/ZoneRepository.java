package org.example.ishtirak.server.repository;

import org.example.ishtirak.server.model.Zone;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Spring Data repository for Zone; queries are derived from the method names.
 * The IgnoreCase checks enforce unique zone names regardless of case.
 */
public interface ZoneRepository extends JpaRepository<Zone, Integer> {
    List<Zone> findAllByOrderByNameAsc();

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Integer id);
}
