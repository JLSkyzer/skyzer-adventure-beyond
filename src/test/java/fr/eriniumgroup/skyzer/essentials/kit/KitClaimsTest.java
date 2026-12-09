package fr.eriniumgroup.skyzer.essentials.kit;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class KitClaimsTest {
    @Test void jamaisReclame() { assertEquals(0, KitClaims.remainingMillis(null, 1000, 3600)); }
    @Test void delaiEnCours() { assertEquals(1_800_000, KitClaims.remainingMillis(0L, 1_800_000, 3600)); }
    @Test void usageUniqueDejaReclame() { assertEquals(Long.MAX_VALUE, KitClaims.remainingMillis(0L, 9_999_999, -1)); }
    @Test void sansDelai() { assertEquals(0, KitClaims.remainingMillis(0L, 5, 0)); }
    @Test void delaiEcoule() { assertEquals(0, KitClaims.remainingMillis(0L, 4_000_000, 3600)); }

    @Test void exempleDepartListeDansIndex() throws IOException {
        try (var in = KitClaimsTest.class.getResourceAsStream("/defaults/skyzer_beyond/index.txt")) {
            assertNotNull(in);
            assertTrue(new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().anyMatch(l -> l.strip().equals("kits/depart.json")));
        }
    }

    @Test void exempleDepartExiste() throws IOException {
        try (var in = KitClaimsTest.class.getResourceAsStream("/defaults/skyzer_beyond/kits/depart.json")) {
            assertNotNull(in);
            String s = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            assertTrue(s.contains("\"starter\": true") && s.contains("minecraft:bread"));
        }
    }
}
