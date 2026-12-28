package fr.eriniumgroup.skyzer.world.guardian.arena;

import fr.eriniumgroup.skyzer.world.guardian.GuardianConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * L'arène d'un Gardien sert à tous les joueurs suivants : son sol, ses colonnes et le vide au-dessus ne se cassent ni ne se
 * bâtissent. Le reste de la Ruine se mine toujours. Rangé par chunk : la question se pose à chaque bloc changé.
 */
public final class ArenaGuard {

    private static final int BELOW = 4, ABOVE = 16;
    /** Chunks autour d'un cœur que son arène peut toucher (rayon de 32 au plus). */
    private static final int REACH = 2;

    private static volatile Map<ResourceKey<Level>, Map<Long, List<BlockPos>>> snapshot = Map.of();

    private ArenaGuard() {}

    static void publish(Collection<ArenaRegistry.ArenaInfo> arenas) {
        Map<ResourceKey<Level>, Map<Long, List<BlockPos>>> out = new HashMap<>();
        for (ArenaRegistry.ArenaInfo a : arenas) {
            ChunkPos c = new ChunkPos(a.pos());
            for (int dx = -REACH; dx <= REACH; dx++) {
                for (int dz = -REACH; dz <= REACH; dz++) {
                    out.computeIfAbsent(a.dim(), k -> new HashMap<>())
                            .computeIfAbsent(ChunkPos.asLong(c.x + dx, c.z + dz), k -> new ArrayList<>()).add(a.pos());
                }
            }
        }
        snapshot = out;
    }

    public static void clear() {
        snapshot = Map.of();
    }

    public static boolean protects(Level level, BlockPos pos) {
        Map<Long, List<BlockPos>> dim = snapshot.get(level.dimension());
        List<BlockPos> cores = dim == null ? null : dim.get(ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4));
        if (cores == null) {
            return false;
        }
        int radius = GuardianConfig.PROTECTED_RADIUS.get();
        for (BlockPos core : cores) {
            int dx = pos.getX() - core.getX(), dy = pos.getY() - core.getY(), dz = pos.getZ() - core.getZ();
            if (radius > 0 && dy >= -BELOW && dy <= ABOVE && dx * dx + dz * dz <= radius * radius) {
                return true;
            }
        }
        return false;
    }
}
