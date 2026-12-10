package fr.eriniumgroup.skyzer.actionlog.capture;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.actionlog.ActionLogService;
import fr.eriniumgroup.skyzer.actionlog.ActionRecord;
import fr.eriniumgroup.skyzer.actionlog.ActionType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Explosions : une ligne par bloc réellement détruit (les protections ont déjà filtré la liste). */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class ExplosionCapture {

    private ExplosionCapture() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDetonate(ExplosionEvent.Detonate e) {
        Explosion explosion = e.getExplosion();
        if (!(e.getLevel() instanceof ServerLevel level) || !explosion.interactsWithBlocks()) {
            return;
        }
        ActionLogService.get(level.getServer()).ifPresent(log -> {
            long start = System.nanoTime();
            Actors.Actor actor = Actors.of(explosion.getIndirectSourceEntity());
            Entity exploder = explosion.getExploder();
            String cause = exploder != null ? "#" + EntityType.getKey(exploder.getType())
                    : explosion.getDamageSource().getMsgId();
            long now = System.currentTimeMillis();
            for (BlockPos pos : e.getAffectedBlocks()) {
                BlockState state = level.getBlockState(pos);
                if (!state.isAir()) {
                    log.record(level.dimension(), new ActionRecord(now, ActionType.EXPLOSION, pos.getX(), pos.getY(),
                            pos.getZ(), actor.id(), actor.name(),
                            BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString(), 1, cause));
                }
            }
            log.metrics().add(System.nanoTime() - start);
        });
    }
}
