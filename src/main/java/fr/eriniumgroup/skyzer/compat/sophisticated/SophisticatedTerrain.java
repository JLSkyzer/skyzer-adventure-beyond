package fr.eriniumgroup.skyzer.compat.sophisticated;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.domain.DomainAction;
import fr.eriniumgroup.skyzer.protection.guard.Actor;
import fr.eriniumgroup.skyzer.protection.guard.TerrainGuard;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;

import java.util.function.BiPredicate;

/** Sacs Sophisticated : pompe et dépôt rapide demandent aux mods de protection ; ils demanderont au nôtre. */
public final class SophisticatedTerrain {

    private SophisticatedTerrain() {}

    public static void init() {
        try {
            BiPredicate<Player, BlockPos> check = (p, pos) -> TerrainGuard.allows(p.level(), pos, Actor.of(p), DomainAction.CONTAINER);
            Class.forName("net.p3pp3rf1y.sophisticatedcore.util.WorldHelper").getMethod("addAdditionalInteractionCheck", BiPredicate.class).invoke(null, check);
        } catch (ReflectiveOperationException e) {
            SkyzerBeyond.LOGGER.warn("[Domaines] Sophisticated Core : contrôle non inscrit", e);
        }
    }
}
