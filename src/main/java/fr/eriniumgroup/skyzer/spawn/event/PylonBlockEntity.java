package fr.eriniumgroup.skyzer.spawn.event;

import fr.eriniumgroup.skyzer.protection.OwnedBlockEntity;
import fr.eriniumgroup.skyzer.spawn.SpawnBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Relève l'état global des événements toutes les 20 ticks et l'exprime en lumière, particules et propriété d'état du bloc. */
public final class PylonBlockEntity extends OwnedBlockEntity {

    public PylonBlockEntity(BlockPos pos, BlockState state) {
        super(SpawnBlocks.PYLONE_BE.get(), pos, state);
    }

    public WorldEventStatus.State state() {
        return WorldEventStatus.State.values()[getBlockState().getValue(PylonBlock.MOOD).ordinal()];
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PylonBlockEntity be) {
        if (!(level instanceof ServerLevel sl)) {
            return;
        }
        long t = sl.getGameTime();
        WorldEventStatus.State overall = t % 20 == 0 ? WorldEventStatus.overall(WorldEventRegistry.statuses(sl.getServer())) : be.state();
        if (PylonInfo.announcingRunning(t)) {
            overall = WorldEventStatus.State.RUNNING;
        }
        if (t % 20 == 0 && PylonBlock.Mood.of(overall) != state.getValue(PylonBlock.MOOD)) {
            sl.setBlock(pos, state.setValue(PylonBlock.MOOD, PylonBlock.Mood.of(overall)), 3);
        }
        double x = pos.getX() + 0.5, y = pos.getY() + 1.5, z = pos.getZ() + 0.5;
        switch (overall) {
            case CALM -> {
                if (t % 20 == 0) {
                    sl.sendParticles(ParticleTypes.END_ROD, x, y + sl.random.nextInt(6), z, 1, 0.6, 0.3, 0.6, 0.01);
                }
            }
            case IMMINENT -> {
                if (t % 4 == 0) {
                    sl.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, y + sl.random.nextInt(8), z, 2, 0.6, 0.4, 0.6, 0.02);
                }
            }
            case RUNNING -> {
                if (t % 2 == 0) {
                    double a = t * 0.3;
                    sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, x + Math.cos(a) * 0.9, y + (t % 40) * 0.15, z + Math.sin(a) * 0.9, 1, 0, 0, 0, 0);
                }
            }
        }
    }
}
