package fr.eriniumgroup.skyzer.sceau;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Publie {@link SceauAuthenticatedEvent} pour les joueurs auxquels le Sceau ne s'applique pas (solo, LAN, en ligne). */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class SceauLoginPublisher {

    private SceauLoginPublisher() {}

    /** Si le Sceau est actif, la publication est faite par l'authentification elle-même. */
    static boolean publishesOnLogin(boolean sceauActive) {
        return !sceauActive;
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            boolean active = SceauState.activeFor(p.server, p.connection.connection);
            if (publishesOnLogin(active)) {
                MinecraftForge.EVENT_BUS.post(new SceauAuthenticatedEvent(p, false, false, false));
            }
        }
    }
}
