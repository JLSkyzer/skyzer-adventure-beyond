package fr.eriniumgroup.skyzer.actionlog;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.actionlog.capture.ContainerTracker;
import fr.eriniumgroup.skyzer.actionlog.lookup.InspectMode;
import fr.eriniumgroup.skyzer.actionlog.lookup.LookupPages;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Démarrage, mesure par tick, purge quotidienne et arrêt. À l'arrêt, les conteneurs encore ouverts sont soldés et la
 * file vidée dès {@code ServerStoppingEvent} ; l'écrivain n'est fermé qu'à {@code ServerStoppedEvent}, pour que les
 * derniers événements (déconnexions) soient encore écrits.
 */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class ActionLogLifecycle {

    private static final int PURGE_PERIOD_TICKS = 24 * 3600 * 20;
    private static int ticks;

    private ActionLogLifecycle() {}

    @SubscribeEvent
    public static void onStarted(ServerStartedEvent e) {
        ticks = 0;
        ActionLogService.start(e.getServer());
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) {
            return;
        }
        ActionLogService.get(e.getServer()).ifPresent(s -> {
            s.metrics().endTick();
            if (++ticks >= PURGE_PERIOD_TICKS) {
                ticks = 0;
                s.purge();
            }
        });
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onStopping(ServerStoppingEvent e) {
        ContainerTracker.settleAll(e.getServer());
        ActionLogService.flushNow();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onStopped(ServerStoppedEvent e) {
        ActionLogService.stop();
        ContainerTracker.clear();
        InspectMode.clear();
        LookupPages.clear();
    }
}
