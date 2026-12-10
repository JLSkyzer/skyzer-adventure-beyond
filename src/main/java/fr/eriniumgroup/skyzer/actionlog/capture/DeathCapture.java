package fr.eriniumgroup.skyzer.actionlog.capture;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.actionlog.ActionLogService;
import fr.eriniumgroup.skyzer.actionlog.ActionRecord;
import fr.eriniumgroup.skyzer.actionlog.ActionType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Morts de joueurs : le mort est l'acteur, la cible est le tueur, {@code extra} le type de dégât. */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class DeathCapture {

    private DeathCapture() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer) {
            return;
        }
        ActionLogService.get(p.server).ifPresent(log -> {
            long start = System.nanoTime();
            Actors.Actor victim = Actors.of(p);
            BlockPos at = p.blockPosition();
            log.record(p.level().dimension(), new ActionRecord(System.currentTimeMillis(), ActionType.PLAYER_DEATH,
                    at.getX(), at.getY(), at.getZ(), victim.id(), victim.name(),
                    Actors.of(e.getSource().getEntity()).name(), 1, e.getSource().getMsgId()));
            log.metrics().add(System.nanoTime() - start);
        });
    }
}
