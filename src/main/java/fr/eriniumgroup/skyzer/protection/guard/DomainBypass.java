package fr.eriniumgroup.skyzer.protection.guard;

import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.domain.DomainPermissions;
import net.minecraft.server.level.ServerPlayer;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Contournement du staff : éteint à chaque connexion, allumé par {@code /skz domain bypass} (E5.7). */
public final class DomainBypass {

    private static final Set<UUID> ACTIVE = ConcurrentHashMap.newKeySet();

    private DomainBypass() {}

    /** @return le nouvel état */
    public static boolean toggle(ServerPlayer p) {
        if (ACTIVE.remove(p.getUUID())) {
            return false;
        }
        ACTIVE.add(p.getUUID());
        return true;
    }

    public static boolean active(ServerPlayer p) {
        return ACTIVE.contains(p.getUUID()) && Perms.has(p, DomainPermissions.BYPASS, p.hasPermissions(2));
    }

    public static void forget(UUID player) {
        ACTIVE.remove(player);
    }

    public static void clear() {
        ACTIVE.clear();
    }
}
