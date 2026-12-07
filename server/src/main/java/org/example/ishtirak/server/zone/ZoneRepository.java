package org.example.ishtirak.server.zone;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/**
 * Spring Data repository for Zone; queries are derived from the method names.
 * The IgnoreCase checks enforce unique zone names regardless of case.
 */
public interface ZoneRepository extends JpaRepository<Zone, Integer> {
    /**
     * Lists every zone.
     *
     * @return all zones sorted by name
     */
    List<Zone> findAllByOrderByNameAsc();

    /**
     * Checks whether a zone name is taken, ignoring case.
     *
     * @param name the name to look for
     * @return true if a zone has this name
     */
    boolean existsByNameIgnoreCase(String name);

    /**
     * Checks whether a zone name is taken by another zone, ignoring case.
     *
     * @param name the name to look for
     * @param id   id of the zone to leave out of the check
     * @return true if a zone other than the given one has this name
     */
    boolean existsByNameIgnoreCaseAndIdNot(String name, Integer id);
}
