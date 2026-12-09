package fr.eriniumgroup.skyzer.protection;

import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import net.minecraft.server.level.ServerPlayer;

/** Droit de gérer un bloc : propriétaire réel ou staff. */
public final class Ownership {

    private Ownership() {}

    public static boolean canManage(ServerPlayer p, OwnedBlockEntity be) {
        if (!Guard.realPlayer(p)) {
            return false; // faux joueurs refusés avant toute comparaison d'UUID
        }
        return (be.owner() != null && p.getUUID().equals(be.owner())) || Perms.isStaff(p);
    }
}
