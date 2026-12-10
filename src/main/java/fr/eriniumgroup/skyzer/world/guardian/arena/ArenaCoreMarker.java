package fr.eriniumgroup.skyzer.world.guardian.arena;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.schem.SchemMarkerHandler;
import fr.eriniumgroup.skyzer.world.guardian.GuardianContent;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Rotation;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** Marqueur {@code arena_core} des grands complexes de M13 : remplace la lodestone par le cœur d'arène. */
public final class ArenaCoreMarker implements SchemMarkerHandler {

    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    @Override
    public void apply(WorldGenLevel level, BlockPos pos, Rotation rotation, CompoundTag data, RandomSource random) {
        String family = data.getString("family");
        for (ArenaFamily f : ArenaFamily.values()) {
            if (f.getSerializedName().equals(family)) {
                level.setBlock(pos, GuardianContent.ARENA_CORE.get().defaultBlockState()
                        .setValue(ArenaCoreBlock.FAMILY, f), 2);
                return;
            }
        }
        if (WARNED.add(family)) {
            SkyzerBeyond.LOGGER.warn("[guardian] repère arena_core : famille inconnue « {} »", family);
        }
    }
}
