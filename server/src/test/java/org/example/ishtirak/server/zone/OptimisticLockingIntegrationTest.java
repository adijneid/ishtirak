package org.example.ishtirak.server.zone;

import org.example.ishtirak.server.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.OptimisticLockingFailureException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Optimistic locking (@Version, migration V3): two users load the same row, both change it, and the
 * second save must fail instead of silently overwriting the first one (lost update).
 */
class OptimisticLockingIntegrationTest extends IntegrationTestBase {

    @Autowired
    private ZoneRepository zoneRepository;

    @Test
    void secondSaveOfAStaleCopyIsRejected() {
        int id = createZone("Koura", false);

        // two independent copies of the same row, both at version 0
        Zone first = zoneRepository.findById(id).orElseThrow();
        Zone second = zoneRepository.findById(id).orElseThrow();

        first.setName("Koura North");
        zoneRepository.saveAndFlush(first);            // version 0 -> 1

        second.setName("Koura South");                 // still carries version 0
        assertThrows(OptimisticLockingFailureException.class, () -> zoneRepository.saveAndFlush(second));

        Zone stored = zoneRepository.findById(id).orElseThrow();
        assertEquals("Koura North", stored.getName(), "the first change must not be overwritten");
        assertEquals(1, stored.getVersion());
    }

    @Test
    void versionStartsAtZeroAndGrowsWithEveryUpdate() {
        int id = createZone("Bterram", false);
        assertEquals(0, jdbc.queryForObject("SELECT version FROM zone WHERE zone_id = ?", Long.class, id));

        assertEquals(200, put("/api/zones/" + id, adminToken, "{\"name\":\"Bterram\",\"isRural\":true}").status());
        assertEquals(1, jdbc.queryForObject("SELECT version FROM zone WHERE zone_id = ?", Long.class, id));
    }
}
