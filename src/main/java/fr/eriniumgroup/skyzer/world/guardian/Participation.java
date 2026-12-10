package fr.eriniumgroup.skyzer.world.guardian;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Dégâts effectifs infligés par joueur, pour désigner les participants d'un combat. */
public final class Participation {

    /** Plafond de joueurs suivis : au-delà, les nouveaux venus sont ignorés. */
    public static final int MAX_TRACKED = 256;

    private final Map<UUID, Double> damage = new LinkedHashMap<>();

    public void recordDamage(UUID player, double effectiveDamage) {
        if (!(effectiveDamage > 0) || damage.size() >= MAX_TRACKED && !damage.containsKey(player)) {
            return;
        }
        damage.merge(player, effectiveDamage, Double::sum);
    }

    /** Joueurs ayant infligé au moins {@code minShare} de la vie effective. */
    public Set<UUID> participants(double effectiveMaxHealth, double minShare) {
        Set<UUID> out = new LinkedHashSet<>();
        double min = effectiveMaxHealth * minShare;
        damage.forEach((id, d) -> {
            if (d >= min - 1e-6) {
                out.add(id);
            }
        });
        return out;
    }

    public double damageOf(UUID player) {
        return damage.getOrDefault(player, 0.0);
    }
}
