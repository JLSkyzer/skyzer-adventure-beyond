package fr.eriniumgroup.skyzer.spawn;

import com.mojang.logging.LogUtils;
import fr.eriniumgroup.skyzer.protection.zone.Zone;
import fr.eriniumgroup.skyzer.protection.zone.ZoneFlag;
import fr.eriniumgroup.skyzer.protection.zone.ZoneService;
import fr.eriniumgroup.skyzer.schem.PlaceSettings;
import fr.eriniumgroup.skyzer.schem.PlacementTask;
import fr.eriniumgroup.skyzer.schem.SchemFile;
import fr.eriniumgroup.skyzer.schem.SchemPlacer;
import fr.eriniumgroup.skyzer.schem.TerrainMode;
import fr.eriniumgroup.skyzer.spawn.site.SiteParams;
import fr.eriniumgroup.skyzer.spawn.site.SiteResult;
import fr.eriniumgroup.skyzer.spawn.site.SpawnSiteFinder;
import fr.eriniumgroup.skyzer.spawn.site.StructureAvoidance;
import fr.eriniumgroup.skyzer.spawn.site.WorldSamplers;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.slf4j.Logger;

import java.util.EnumSet;
import java.util.Map;
import java.util.Optional;

/** Choix du site à la création du monde, puis pose bloquante au démarrage (aucun joueur n'est encore entré). */
public final class SpawnBootstrap {

    private static final Logger LOGGER = LogUtils.getLogger();

    private SpawnBootstrap() {}

    /** Point de réapparition : devant l'entrée, sur la plaque du {@code .schem}. */
    public static BlockPos respawn(BlockPos anchor) {
        return anchor.offset(0, 1, 10);
    }

    @SubscribeEvent
    public static void onCreateSpawn(LevelEvent.CreateSpawnPosition e) {
        if (!SpawnConfig.ENABLED.get() || !(e.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }
        Optional<SchemFile> file = SpawnFootprint.file();
        if (file.isEmpty()) {
            LOGGER.error("[spawn] .schem du spawn introuvable : {} ; spawn vanilla conservé", SpawnConfig.SCHEM.get());
            return;
        }
        SchemFile f = file.get();
        SiteParams p = new SiteParams(SpawnConfig.center(true), SpawnConfig.center(false), SpawnConfig.SEARCH_RADIUS.get(), 16,
                SpawnFootprint.half(f), SpawnConfig.RING_WIDTH.get(), SpawnConfig.ZONE_MARGIN.get(), SpawnConfig.MAX_RELIEF.get(),
                level.getChunkSource().getGenerator().getSeaLevel(), 8);
        long t0 = System.nanoTime();
        var heights = WorldSamplers.heights(level);
        var water = WorldSamplers.water(level);
        var structures = StructureAvoidance.probe(level);
        boolean[][] mask = SpawnFootprint.mask(f);
        SiteResult site = SpawnSiteFinder.find(p, heights, water, structures, mask);
        if (!site.valid() && p.radius() < 1024) {
            // aucun site valable : on élargit une fois (rayon doublé, pas doublé : même nombre de candidats) avant de retenir le moins mauvais
            SiteParams wide = new SiteParams(p.centerX(), p.centerZ(), p.radius() * 2, p.step() * 2, p.footprintHalf(), p.ringWidth(), p.zoneMargin(),
                    p.maxRelief(), p.seaLevel(), p.sampleStep());
            SiteResult second = SpawnSiteFinder.find(wide, heights, water, structures, mask);
            LOGGER.info("[spawn] élargissement à {} blocs : {}", wide.radius(), second.valid() ? "site valable" : second.reason());
            if (second.valid()) {
                site = second;
            }
        }
        if (!site.valid()) {
            LOGGER.warn("[spawn] aucun emplacement valable dans {} blocs : {} ; retenu ({}, {})", p.radius(), site.reason(), site.x(), site.z());
        }
        SpawnState state = SpawnState.get(level.getServer());
        state.chooseSite(site);
        BlockPos rp = respawn(state.anchor());
        e.getSettings().setSpawn(rp, 180f);
        e.setCanceled(true);
        LOGGER.info("[spawn] site choisi ({}, {}, y {}) en {} ms", site.x(), site.z(), site.baseY(), (System.nanoTime() - t0) / 1_000_000L);
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent e) {
        var server = e.getServer();
        SpawnState state = SpawnState.get(server);
        if (state.phase() != SpawnState.Phase.SITE_CHOSEN || !SpawnConfig.ENABLED.get()) {
            return;
        }
        ServerLevel level = server.overworld();
        try {
            place(level, state);
        } catch (RuntimeException ex) {
            LOGGER.error("[spawn] pose impossible, reprise au prochain démarrage (même emplacement)", ex);
        }
    }

    /** Pose bloquante : chunks, terrassement et blocs, avenues, zone, point de réapparition ; l'état ne passe à posé qu'à la fin. */
    public static void place(ServerLevel level, SpawnState state) {
        SchemFile f = SpawnFootprint.file().orElseThrow(() -> new IllegalStateException(".schem du spawn introuvable"));
        BlockPos anchor = state.anchor();
        int half = SpawnFootprint.half(f), ring = SpawnConfig.RING_WIDTH.get(), margin = SpawnConfig.ZONE_MARGIN.get();
        long t0 = System.nanoTime();
        int reach = half + ring + 1;
        for (int cx = Math.floorDiv(anchor.getX() - reach, 16); cx <= Math.floorDiv(anchor.getX() + reach, 16); cx++) {
            for (int cz = Math.floorDiv(anchor.getZ() - reach, 16); cz <= Math.floorDiv(anchor.getZ() + reach, 16); cz++) {
                level.getChunk(cx, cz);
            }
        }
        PlacementTask task = SchemPlacer.place(level, f, anchor, new PlaceSettings(Rotation.NONE, Mirror.NONE, TerrainMode.BEARD,
                fr.eriniumgroup.skyzer.spawn.markers.SpawnMarkers.build(anchor, fr.eriniumgroup.skyzer.spawn.markers.Reperes.bundled())));
        task.onProgress(percent -> LOGGER.info("[spawn] pose {} %", percent));
        task.runToCompletion();
        SpawnAvenues.apply(level, anchor, half, ring);
        int reachZone = half + margin;
        ZoneService.get(level.getServer()).put(new Zone("spawn", Level.OVERWORLD,
                new BoundingBox(anchor.getX() - reachZone, level.getMinBuildHeight(), anchor.getZ() - reachZone,
                        anchor.getX() + reachZone, level.getMaxBuildHeight(), anchor.getZ() + reachZone),
                EnumSet.allOf(ZoneFlag.class)));
        level.setDefaultSpawnPos(respawn(anchor), 180f);
        state.markPlaced(level.getGameTime());
        LOGGER.info("[spawn] posé en {} ms (ancre {})", (System.nanoTime() - t0) / 1_000_000L, anchor);
    }
}
