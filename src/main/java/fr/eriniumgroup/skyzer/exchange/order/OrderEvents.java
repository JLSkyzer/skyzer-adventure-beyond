package fr.eriniumgroup.skyzer.exchange.order;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Expiration des ordres, contrôlée une fois par minute. */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class OrderEvents {

    private OrderEvents() {}

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase == TickEvent.Phase.END && e.getServer().getTickCount() % 1200 == 0) {
            OrderService.expire(e.getServer(), System.currentTimeMillis());
        }
    }
}
