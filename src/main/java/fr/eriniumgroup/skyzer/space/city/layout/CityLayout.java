package fr.eriniumgroup.skyzer.space.city.layout;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Plan de la Cité (fonctions pures) : ponts et biomes, partagés par le générateur, les ponts et FTB Chunks. */
public final class CityLayout {

    public static final int BRIDGE_Y = CityAnchors.TOP_Y;

    public static final List<BridgeSpan> BRIDGES = List.of(
            new BridgeSpan("palace_market", 0, -64, 0, -336, BRIDGE_Y, 1),
            new BridgeSpan("palace_workshop", 64, 0, 336, 0, BRIDGE_Y, 1),
            new BridgeSpan("palace_observatory", 0, 64, 0, 336, BRIDGE_Y, 1),
            new BridgeSpan("palace_gardens", -64, 0, -336, 0, BRIDGE_Y, 1));

    private CityLayout() {}

    public static Optional<BridgeSpan> bridge(String id) {
        return BRIDGES.stream().filter(b -> b.id().equals(id)).findFirst();
    }

    public static Optional<BridgeSpan> bridgeAt(int x, int y, int z) {
        for (BridgeSpan b : BRIDGES) {
            if (b.contains(x, y, z)) {
                return Optional.of(b);
            }
        }
        return Optional.empty();
    }

    /** Une colonne à moins de {@code margin} blocs d'un pont. */
    static boolean nearBridge(int x, int z, int margin) {
        for (BridgeSpan b : BRIDGES) {
            double dx = Math.max(0, Math.max(b.minX() - x, x - b.maxX()));
            double dz = Math.max(0, Math.max(b.minZ() - z, z - b.maxZ()));
            if (dx * dx + dz * dz < (double) margin * margin) {
                return true;
            }
        }
        return false;
    }

    /** Une colonne à moins de {@code margin} blocs d'une île fixe ou d'un pont : aucune structure de monde ici. */
    public static boolean reserved(int x, int z, int margin) {
        for (CityAnchors a : CityAnchors.values()) {
            if (Math.hypot(x - a.x(), z - a.z()) < a.radius() + margin) {
                return true;
            }
        }
        return nearBridge(x, z, margin);
    }

    public static List<BridgeSpan> bridgesInChunk(int chunkX, int chunkZ) {
        int minX = chunkX << 4;
        int minZ = chunkZ << 4;
        List<BridgeSpan> out = new ArrayList<>(1);
        for (BridgeSpan b : BRIDGES) {
            if (b.minX() <= minX + 15 && b.maxX() >= minX && b.minZ() <= minZ + 15 && b.maxZ() >= minZ) {
                out.add(b);
            }
        }
        return out;
    }

    public static boolean chunkHasBridge(int chunkX, int chunkZ) {
        return !bridgesInChunk(chunkX, chunkZ).isEmpty();
    }

    public static CityBiomes biomeAt(int x, int z, double gardenNoise) {
        double d = Math.hypot(x, z);
        if (d < 192) {
            return CityBiomes.CITY_HEART;
        }
        if (d < 640) {
            return gardenNoise > 0.35 ? CityBiomes.FROZEN_GARDENS : CityBiomes.COLLAPSED_QUARTERS;
        }
        return d < 1200 ? CityBiomes.FROZEN_GARDENS : CityBiomes.FROST_ISLES;
    }
}
