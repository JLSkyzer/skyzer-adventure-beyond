package fr.eriniumgroup.skyzer.space.city.contract;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.sceau.SceauAuthenticatedEvent;
import fr.eriniumgroup.skyzer.space.city.City;
import fr.eriniumgroup.skyzer.space.city.quarter.QuarterProgress;
import fr.eriniumgroup.skyzer.space.system.SkyzerDimensions;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Première arrivée dans le système Skyzer : débloque les Contrats « Cité ». */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class SkyzerSystemArrival {

    private SkyzerSystemArrival() {}

    private static void mark(ServerPlayer p) {
        if (City.active() && Guard.realPlayer(p) && SkyzerDimensions.isSkyzer(p.level().dimension())) {
            QuarterProgress.get(p.server).markVisited(p.getUUID());
        }
    }

    @SubscribeEvent
    public static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            mark(p);
        }
    }

    @SubscribeEvent
    public static void authenticated(SceauAuthenticatedEvent e) {
        mark(e.getPlayer());
    }
}
