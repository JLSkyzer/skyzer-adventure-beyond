package fr.eriniumgroup.skyzer.exchange.trade;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.network.Guard;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Ce qui met fin à un échange, la demande par clic accroupi et la reprise au démarrage. */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class TradeEvents {

    private TradeEvents() {}

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            TradeService s = TradeService.get(p.server);
            s.cancelFor(p, TradeService.CancelReason.DISCONNECT);
            s.forget(p.getUUID());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDeath(LivingDeathEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            TradeService.get(p.server).cancelFor(p, TradeService.CancelReason.DEATH);
        }
    }

    /** Le client ferme son écran sans le dire en changeant de dimension : l'échange s'arrête. */
    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            TradeService.get(p.server).cancelFor(p, TradeService.CancelReason.INVALID);
        }
    }

    /** Avant l'enregistrement final : les objets retournent dans les inventaires qui vont être écrits. */
    @SubscribeEvent
    public static void onStopping(ServerStoppingEvent e) {
        TradeService.get(e.getServer()).cancelAll(TradeService.CancelReason.CLOSED);
    }

    @SubscribeEvent
    public static void onStarted(ServerStartedEvent e) {
        TradeService.get(e.getServer()).recover();
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase == TickEvent.Phase.END) {
            TradeService.get(e.getServer()).tick();
        }
    }

    @SubscribeEvent
    public static void onInteract(PlayerInteractEvent.EntityInteract e) {
        if (e.getLevel().isClientSide || e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !(e.getTarget() instanceof ServerPlayer target) || !p.isShiftKeyDown()
                || !Guard.realPlayer(p) || !Guard.realPlayer(target)) {
            return;
        }
        TradeCommands.request(p, target);
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }
}
