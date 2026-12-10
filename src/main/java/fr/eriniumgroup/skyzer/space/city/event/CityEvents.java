package fr.eriniumgroup.skyzer.space.city.event;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.space.city.City;
import fr.eriniumgroup.skyzer.spawn.event.WorldEventRegistry;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/** Enregistrement et horloge des événements de la Cité (rien quand la Cité est coupée). */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class CityEvents {

    private static final List<CityEvent> EVENTS = List.of(FrostStormEvent.INSTANCE, ResonanceEvent.INSTANCE);
    private static boolean registered;

    private CityEvents() {}

    @SubscribeEvent
    public static void started(ServerStartedEvent e) {
        MinecraftServer server = e.getServer();
        if (!City.active()) {
            return;
        }
        EVENTS.forEach(ev -> ev.load(server));
        if (!registered) {
            EVENTS.forEach(WorldEventRegistry::register);
            registered = true;
        }
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent e) {
        if (registered) {
            EVENTS.forEach(ev -> WorldEventRegistry.unregister(ev.id()));
            registered = false;
        }
        EVENTS.forEach(CityEvent::reset);
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase == TickEvent.Phase.END && registered) {
            EVENTS.forEach(ev -> ev.tick(e.getServer()));
        }
    }

    @SubscribeEvent
    public static void drops(LivingDropsEvent e) {
        FrostStormEvent.INSTANCE.bonus(e);
    }
}
