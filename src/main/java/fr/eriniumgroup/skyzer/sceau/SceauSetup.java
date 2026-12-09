package fr.eriniumgroup.skyzer.sceau;

import net.minecraftforge.eventbus.api.IEventBus;

/** Branchement du Sceau (login). Les gestionnaires d'événements s'inscrivent seuls par {@code @EventBusSubscriber}. */
public final class SceauSetup {

    private SceauSetup() {}

    public static void init(IEventBus modBus) {
        fr.eriniumgroup.skyzer.core.permission.SkyzerPermissions.init();
    }
}
