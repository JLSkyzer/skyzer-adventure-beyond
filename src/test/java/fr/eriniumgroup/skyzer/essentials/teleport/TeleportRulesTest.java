package fr.eriniumgroup.skyzer.essentials.teleport;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class TeleportRulesTest {
    @Test void permissionLEmporteSurLaConfig() {
        assertEquals(0, TeleportRules.warmupSeconds(0, 3));
        assertEquals(3, TeleportRules.warmupSeconds(-1, 3));
        assertEquals(10, TeleportRules.cooldownSeconds(10, 5));
    }

    @Test void cooldownRestant() {
        assertEquals(40, TeleportRules.remainingCooldownTicks(1000, 1060, 5));
        assertEquals(0, TeleportRules.remainingCooldownTicks(1000, 1100, 5));
    }

    @Test void mouvement() {
        assertFalse(TeleportRules.movedTooFar(new Vec3(0, 64, 0), new Vec3(0.3, 64, 0.3), 0.5));
        assertTrue(TeleportRules.movedTooFar(new Vec3(0, 64, 0), new Vec3(0.6, 64, 0), 0.5));
        assertTrue(TeleportRules.movedTooFar(new Vec3(0, 64, 0), new Vec3(0, 65, 0), 0.5));
    }

    @Test void cooldownsDeLaConfig() {
        Map<String, Integer> m = TeleportRules.parseCooldowns(List.of("home=5", "rtp=300", "faux", "tpa=-1"));
        assertEquals(5, m.get("home"));
        assertEquals(300, m.get("rtp"));
        assertEquals(2, m.size());
    }
}
