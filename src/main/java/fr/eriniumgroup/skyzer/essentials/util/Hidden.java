package fr.eriniumgroup.skyzer.essentials.util;

import net.minecraft.server.level.ServerPlayer;

import java.util.Collections;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Joueurs invisibles (/vanish, tâche 15) ; consulté par /near et /tpa. */
public final class Hidden {

    private static final Set<UUID> HIDDEN = Collections.newSetFromMap(new ConcurrentHashMap<>());

    private Hidden() {}

    public static boolean isHidden(ServerPlayer p) {
        return HIDDEN.contains(p.getUUID());
    }

    public static void set(UUID id, boolean hidden) {
        if (hidden) {
            HIDDEN.add(id);
        } else {
            HIDDEN.remove(id);
        }
    }
}
