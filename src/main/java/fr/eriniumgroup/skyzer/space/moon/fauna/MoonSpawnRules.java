package fr.eriniumgroup.skyzer.space.moon.fauna;

import fr.eriniumgroup.skyzer.space.Space;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ServerLevelAccessor;

/** Aucune apparition tant que l'espace est coupé. */
public final class MoonSpawnRules {

    private MoonSpawnRules() {}

    private static boolean ground(ServerLevelAccessor level, BlockPos pos) {
        return Space.active(level.getLevel()) && !level.getBlockState(pos.below()).isAir();
    }

    public static boolean grazer(EntityType<RegolithGrazer> type, ServerLevelAccessor level, MobSpawnType reason,
                                 BlockPos pos, RandomSource random) {
        return ground(level, pos);
    }

    public static boolean skimmer(EntityType<CraterSkimmer> type, ServerLevelAccessor level, MobSpawnType reason,
                                  BlockPos pos, RandomSource random) {
        return ground(level, pos);
    }

    /** De nuit seulement, à l'abri des lumières posées. */
    public static boolean stalker(EntityType<UmbralStalker> type, ServerLevelAccessor level, MobSpawnType reason,
                                  BlockPos pos, RandomSource random) {
        return ground(level, pos) && level.getDifficulty() != Difficulty.PEACEFUL && !level.getLevel().isDay()
                && level.getBrightness(LightLayer.BLOCK, pos) == 0;
    }
}
