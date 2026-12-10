package fr.eriniumgroup.skyzer.space.city.event;

import fr.eriniumgroup.skyzer.space.city.CityConfig;
import fr.eriniumgroup.skyzer.space.city.CityContent;
import fr.eriniumgroup.skyzer.space.city.mob.EchoEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;

/** Échos de la tempête : autour de chaque joueur, sur un sol plein d'un chunk chargé, en nombre borné. */
public final class StormEchoSpawner {

    private StormEchoSpawner() {}

    public static void spawn(ServerLevel level, ServerPlayer p) {
        if (level.getDifficulty() == Difficulty.PEACEFUL || p.isCreative()) {
            return;
        }
        int multiplier = CityConfig.FROST_STORM_ECHOES.get();
        int cap = Math.min(10, multiplier * 2);
        int near = level.getEntitiesOfClass(EchoEntity.class, new AABB(p.blockPosition()).inflate(48)).size();
        RandomSource r = p.getRandom();
        for (int attempt = 0; attempt < multiplier && near < cap; attempt++) {
            double a = r.nextDouble() * Math.PI * 2;
            double d = 16 + r.nextDouble() * 24;
            int x = (int) Math.floor(p.getX() + Math.cos(a) * d);
            int z = (int) Math.floor(p.getZ() + Math.sin(a) * d);
            if (!level.hasChunk(x >> 4, z >> 4)) {
                continue; // jamais de chargement forcé
            }
            BlockPos at = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
            if (at.getY() <= level.getMinBuildHeight() || !level.getBlockState(at.below()).isFaceSturdy(level, at.below(), Direction.UP)) {
                continue;
            }
            EchoEntity echo = CityContent.ECHO.get().create(level);
            if (echo == null) {
                return;
            }
            echo.moveTo(x + 0.5, at.getY(), z + 0.5, r.nextFloat() * 360, 0);
            if (!level.noCollision(echo)) {
                continue;
            }
            echo.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null, null);
            level.addFreshEntity(echo);
            near++;
        }
    }

    public static void dissipate(ServerLevel level) {
        List<EchoEntity> all = new ArrayList<>();
        level.getEntities(CityContent.ECHO.get(), e -> true, all);
        all.forEach(EchoEntity::dissipate);
    }
}
