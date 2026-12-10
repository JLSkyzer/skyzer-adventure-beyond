package fr.eriniumgroup.skyzer.space.city.quarter;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.protection.zone.Zone;
import fr.eriniumgroup.skyzer.protection.zone.ZoneFlag;
import fr.eriniumgroup.skyzer.protection.zone.ZoneService;
import fr.eriniumgroup.skyzer.schem.PlaceSettings;
import fr.eriniumgroup.skyzer.schem.SchemFile;
import fr.eriniumgroup.skyzer.schem.SchemLibrary;
import fr.eriniumgroup.skyzer.schem.SchemMarker;
import fr.eriniumgroup.skyzer.schem.SchemPlacer;
import fr.eriniumgroup.skyzer.schem.TerrainMode;
import fr.eriniumgroup.skyzer.space.city.City;
import fr.eriniumgroup.skyzer.space.city.layout.CityAnchors;
import fr.eriniumgroup.skyzer.space.system.SkyzerDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Pose des cinq structures au premier démarrage où la Cité est active, avec leurs zones protégées et leurs repères.
 * Une structure absente ou en échec n'est pas marquée posée : elle sera reprise au démarrage suivant.
 */
public final class QuarterPlacer {

    private QuarterPlacer() {}

    public static void placeAll(MinecraftServer server) {
        ServerLevel city = server.getLevel(SkyzerDimensions.FROZEN_CITY);
        if (city == null || !City.active()) {
            return;
        }
        CityState state = CityState.get(server);
        for (Quarter q : Quarter.values()) {
            if (state.placed(q)) {
                continue;
            }
            Optional<SchemFile> file = SchemLibrary.get(q.schem());
            if (file.isEmpty()) {
                SkyzerBeyond.LOGGER.warn("[Cité] structure {} absente : quartier non posé", q.schem());
                continue;
            }
            try {
                long start = System.currentTimeMillis();
                place(city, q, file.get(), new BlockPos(q.anchor().x(), CityAnchors.TOP_Y, q.anchor().z()));
                SkyzerBeyond.LOGGER.info("[Cité] quartier posé : {} en {} ms", q.id(), System.currentTimeMillis() - start);
            } catch (RuntimeException e) {
                SkyzerBeyond.LOGGER.error("[Cité] pose de {} en échec", q.id(), e);
            }
        }
    }

    public static void place(ServerLevel level, Quarter q, SchemFile file, BlockPos origin) {
        SchemPlacer.place(level, file, origin,
                new PlaceSettings(Rotation.NONE, Mirror.NONE, TerrainMode.NONE, Map.of())).runToCompletion();
        BlockPos base = origin.offset(file.offset());
        CityState state = CityState.get(level.getServer());
        Map<String, List<BlockPos>> points = new LinkedHashMap<>();
        for (SchemMarker m : file.markers()) {
            if (m.type().equals("city_point")) {
                points.computeIfAbsent(m.data().getString("kind"), k -> new ArrayList<>()).add(base.offset(m.pos()));
            }
        }
        for (int y = 0; y < file.height(); y++) {
            for (int z = 0; z < file.length(); z++) {
                for (int x = 0; x < file.width(); x++) {
                    if (file.stateStringAt(x, y, z).startsWith("skyzer_beyond:city_lamp")) {
                        points.computeIfAbsent("lamp", k -> new ArrayList<>()).add(base.offset(x, y, z));
                    }
                }
            }
        }
        points.forEach((kind, list) -> state.setPoints(q, kind, list));
        ZoneService.get(level.getServer()).put(zone(level, q, base, file));
        state.markPlaced(q);
    }

    private static Zone zone(ServerLevel level, Quarter q, BlockPos base, SchemFile file) {
        BoundingBox box = new BoundingBox(base.getX() - 2, base.getY() - 2, base.getZ() - 2,
                base.getX() + file.width() + 1, base.getY() + file.height() + 1, base.getZ() + file.length() + 1);
        return new Zone("city_" + q.id(), level.dimension(), box, EnumSet.of(ZoneFlag.NO_BUILD, ZoneFlag.NO_EXPLOSION,
                ZoneFlag.NO_FIRE_SPREAD, ZoneFlag.NO_FLUID_INFLOW, ZoneFlag.NO_CLAIM, ZoneFlag.NO_ETAL));
    }
}
