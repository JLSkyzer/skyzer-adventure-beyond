package fr.eriniumgroup.skyzer.warehouse;

import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.permission.Perms;
import fr.eriniumgroup.skyzer.crew.CrewIndex;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.domain.DomainIndex;
import fr.eriniumgroup.skyzer.protection.OwnedBlockEntity;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/** Qui se sert d'un Entrepôt (S11) : dans un Domaine, ses règles ; ailleurs, le poseur et son Équipage. */
public final class WarehouseAccess {

    private WarehouseAccess() {}

    public static boolean may(ServerPlayer p, OwnedBlockEntity be) {
        Level level = be.getLevel();
        if (level == null || !Guard.realPlayer(p)) {
            return false;
        }
        if (DomainIndex.at(level.dimension(), be.getBlockPos()) != null) {
            return TerrainGuard.check(level, be.getBlockPos(), p, DomainAction.CONTAINER);
        }
        return be.owner() == null || be.owner().equals(p.getUUID()) || CrewIndex.sameCrew(be.owner(), p.getUUID()) || Perms.isStaff(p);
    }
}
