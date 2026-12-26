package fr.eriniumgroup.skyzer.client.domain;

import fr.eriniumgroup.skyzer.domain.net.DomainArea;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Domaines proches, tels que reçus du serveur. Lu aussi par les fils de rendu de la carte. */
public final class ClientDomains {

    private record Known(ResourceLocation dim, List<DomainArea> areas, Map<Long, DomainArea> byChunk) {}

    private static final Known NONE = new Known(new ResourceLocation("none"), List.of(), Map.of());
    private static volatile Known known = NONE;

    private ClientDomains() {}

    static void set(ResourceLocation dim, List<DomainArea> areas) {
        Map<Long, DomainArea> m = new HashMap<>();
        areas.forEach(a -> {
            for (long c : a.chunks()) {
                m.put(c, a);
            }
        });
        known = new Known(dim, List.copyOf(areas), Map.copyOf(m));
    }

    public static void clear() {
        known = NONE;
    }

    public static List<DomainArea> in(ResourceKey<Level> dim) {
        Known k = known;
        return k.dim().equals(dim.location()) ? k.areas() : List.of();
    }

    @Nullable
    public static DomainArea at(ResourceKey<Level> dim, int chunkX, int chunkZ) {
        Known k = known;
        return k.dim().equals(dim.location()) ? k.byChunk().get(ChunkPos.asLong(chunkX, chunkZ)) : null;
    }
}
