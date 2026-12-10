package fr.eriniumgroup.skyzer.world.sentinel;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Rotation;
import net.minecraftforge.event.ForgeEventFactory;

/** Repère {@code sentinel {kind, count}} : sert aux Ruines (M13) et aux structures de M16 et M17. */
public final class SentinelMarker {

    private static final int MAX_COUNT = 6;

    private SentinelMarker() {}

    public static void apply(WorldGenLevel level, BlockPos pos, Rotation rotation, CompoundTag data, RandomSource random) {
        EntityType<? extends SentinelBase> type = SentinelEntities.byKind(data.getString("kind"));
        if (type == null) {
            return;
        }
        int count = Mth.clamp(data.contains("count") ? data.getInt("count") : 1, 1, MAX_COUNT);
        for (int i = 0; i < count; i++) {
            SentinelBase sentinel = type.create(level.getLevel());
            if (sentinel == null) {
                return;
            }
            double jx = count > 1 ? random.nextDouble() * 2 - 1 : 0;
            double jz = count > 1 ? random.nextDouble() * 2 - 1 : 0;
            sentinel.moveTo(pos.getX() + 0.5 + jx, pos.getY(), pos.getZ() + 0.5 + jz, random.nextFloat() * 360F, 0);
            sentinel.setHome(pos);
            ForgeEventFactory.onFinalizeSpawn(sentinel, level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE,
                    null, null);
            sentinel.setPersistenceRequired();
            level.addFreshEntityWithPassengers(sentinel);
        }
    }
}
