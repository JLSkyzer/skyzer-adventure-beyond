package fr.eriniumgroup.skyzer.essentials.combat;

import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.crew.CrewCombat;
import fr.eriniumgroup.skyzer.essentials.EssentialsConfig;
import fr.eriniumgroup.skyzer.essentials.EssentialsPermissions;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.living.LivingHurtEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Qui se bat contre un joueur en ce moment : ni téléportation, ni fuite par la déconnexion. Fil serveur seulement. */
public final class CombatTag {

    /** Tick où le combat s'arrête. Gardé à la déconnexion : revenir n'efface rien. */
    private static final Map<UUID, Long> UNTIL = new HashMap<>();

    private CombatTag() {}

    public static int secondsLeft(ServerPlayer p) {
        long left = UNTIL.getOrDefault(p.getUUID(), 0L) - p.server.getTickCount();
        return (int) Math.max(0, (left + 19) / 20);
    }

    /** Vrai si ce joueur est retenu par un combat. */
    public static boolean holds(ServerPlayer p) {
        return secondsLeft(p) > 0 && !Perms.get(p, EssentialsPermissions.COMBAT_BYPASS);
    }

    /** Un coup entre joueurs, y compris par un projectile, une potion ou un animal apprivoisé. */
    public static void onHurt(LivingHurtEvent e) {
        if (e.isCanceled() || e.getAmount() <= 0 || !(e.getEntity() instanceof ServerPlayer victim) || !EssentialsConfig.COMBAT_ENABLED.get()) {
            return;
        }
        UUID by = CrewCombat.ownerOf(e.getSource().getEntity());
        if (by == null) {
            by = CrewCombat.ownerOf(e.getSource().getDirectEntity());
        }
        if (by == null || by.equals(victim.getUUID())) {
            return;
        }
        ServerPlayer attacker = victim.server.getPlayerList().getPlayer(by);
        if (attacker != null && attacker.isCreative()) {
            return;
        }
        tag(victim);
        if (attacker != null) {
            tag(attacker);
        }
    }

    public static void tag(ServerPlayer p) {
        boolean fresh = secondsLeft(p) == 0;
        UNTIL.put(p.getUUID(), p.server.getTickCount() + EssentialsConfig.COMBAT_SECONDS.get() * 20L);
        if (fresh && holds(p)) {
            p.displayClientMessage(Texts.tr("essentials.combat.start"), true);
        }
    }

    public static void tick(MinecraftServer server) {
        if (UNTIL.isEmpty()) {
            return;
        }
        long now = server.getTickCount();
        UNTIL.entrySet().removeIf(e -> {
            if (e.getValue() > now) {
                return false;
            }
            ServerPlayer p = server.getPlayerList().getPlayer(e.getKey());
            if (p != null && !Perms.get(p, EssentialsPermissions.COMBAT_BYPASS)) {
                p.displayClientMessage(Texts.tr("essentials.combat.end"), true);
            }
            return true;
        });
    }

    /** Fin du combat : mort, ou tests. */
    public static void clear(UUID id) {
        UNTIL.remove(id);
    }

    static void reset() {
        UNTIL.clear();
    }
}
