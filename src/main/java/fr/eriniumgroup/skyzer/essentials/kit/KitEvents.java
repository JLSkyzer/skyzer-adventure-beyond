package fr.eriniumgroup.skyzer.essentials.kit;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.essentials.EssentialsConfig;
import fr.eriniumgroup.skyzer.sceau.SceauAuthenticatedEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Kit de départ : une seule fois, à l'entrée réelle (après le Sceau, ou à la connexion si le Sceau est inactif). */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class KitEvents {

    private KitEvents() {}

    @SubscribeEvent
    public static void onEnter(SceauAuthenticatedEvent e) {
        ServerPlayer p = e.getPlayer();
        String id = EssentialsConfig.STARTER_KIT.get();
        if (id.isEmpty()) {
            return;
        }
        KitService svc = KitService.get(p.server);
        if (!svc.hasClaimed(p.getUUID(), id)) {
            svc.claim(p, id, true);
        }
    }
}
