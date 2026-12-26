package fr.eriniumgroup.skyzer.client.compat.xaero;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraftforge.fml.ModList;
import xaero.hud.minimap.BuiltInHudModules;
import xaero.map.WorldMapSession;

/** Les Domaines ont changé : les cartes de Xaero se redessinent. Une version inattendue coûte l'affichage, rien d'autre. */
public final class XaeroRefresh {

    private static boolean mapBroken, minimapBroken;

    private XaeroRefresh() {}

    /** Sur le fil client. */
    public static void run(ResourceKey<Level> dim) {
        if (!mapBroken && ModList.get().isLoaded("xaeroworldmap")) {
            try {
                OnMap.refresh(dim);
            } catch (LinkageError | RuntimeException e) {
                mapBroken = true;
                SkyzerBeyond.LOGGER.warn("[Domains] Xaero's World Map: unexpected version, Domains will no longer be updated on it", e);
            }
        }
        if (!minimapBroken && ModList.get().isLoaded("xaerominimap")) {
            try {
                OnMinimap.refresh();
            } catch (LinkageError | RuntimeException e) {
                minimapBroken = true;
                SkyzerBeyond.LOGGER.warn("[Domains] Xaero's Minimap: unexpected version, Domains will no longer be updated on it", e);
            }
        }
    }

    /** À part : ne se charge que si le mod est là. */
    private static final class OnMap {
        static void refresh(ResourceKey<Level> dim) {
            WorldMapSession session = WorldMapSession.getCurrentSession();
            var world = session == null ? null : session.getMapProcessor().getMapWorld();
            var known = world == null ? null : world.getDimension(dim);
            if (known != null) {
                known.getHighlightHandler().clearCachedHashes();
            }
        }
    }

    private static final class OnMinimap {
        static void refresh() {
            var session = BuiltInHudModules.MINIMAP.getCurrentSession();
            var writer = session == null ? null : session.getProcessor().getMinimapWriter();
            var handler = writer == null ? null : writer.getDimensionHighlightHandler();
            if (handler != null) {
                handler.requestRefresh();
            }
        }
    }
}
