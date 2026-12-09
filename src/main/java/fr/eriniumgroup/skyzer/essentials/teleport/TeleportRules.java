package fr.eriniumgroup.skyzer.essentials.teleport;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Règles pures de téléportation (testables sans serveur). */
public final class TeleportRules {

    private TeleportRules() {}

    public static int warmupSeconds(int permValue, int configValue) {
        return permValue >= 0 ? permValue : configValue;
    }

    public static int cooldownSeconds(int permValue, int configValue) {
        return permValue >= 0 ? permValue : configValue;
    }

    public static long remainingCooldownTicks(long lastUseTick, long nowTick, int cooldownSeconds) {
        return Math.max(0, lastUseTick + cooldownSeconds * 20L - nowTick);
    }

    /** Distance horizontale et verticale ; la rotation de la tête est ignorée. */
    public static boolean movedTooFar(Vec3 start, Vec3 now, double tolerance) {
        double dx = now.x - start.x, dy = now.y - start.y, dz = now.z - start.z;
        return Math.sqrt(dx * dx + dz * dz) > tolerance || Math.abs(dy) > tolerance;
    }

    public static Map<String, Integer> parseCooldowns(List<? extends String> lines) {
        Map<String, Integer> m = new HashMap<>();
        for (String l : lines) {
            String[] kv = l.split("=", 2);
            try {
                int v = Integer.parseInt(kv[1].trim());
                if (kv.length == 2 && !kv[0].isBlank() && v >= 0) {
                    m.put(kv[0].trim(), v);
                    continue;
                }
            } catch (RuntimeException ignored) {
                // ligne invalide : journalisée ci-dessous
            }
            SkyzerBeyond.LOGGER.warn("[skyzer_beyond] cooldown ignoré (format commande=secondes) : {}", l);
        }
        return m;
    }
}
