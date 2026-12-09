package fr.eriniumgroup.skyzer.sceau;

import net.minecraftforge.eventbus.api.IEventBus;

/** Branchement du Sceau (login). Les gestionnaires d'événements s'inscrivent seuls par {@code @EventBusSubscriber}. */
public final class SceauSetup {

    private SceauSetup() {}

    /** Déclare l'écran et ses préfixes de traduction : à l'initialisation commune (le client les connaît aussi en phase de connexion). */
    public static void declareScreens() {
        fr.eriniumgroup.skyzer.web.WebScreens.declare("sceau", "skyzer_beyond.sceau.page.");
    }

    public static void init(IEventBus modBus) {
        declareScreens();
        fr.eriniumgroup.skyzer.essentials.command.EriniumCommandMapping.addRoots("sceau");
        fr.eriniumgroup.skyzer.sceau.login.SceauLoginNet.init();
        fr.eriniumgroup.skyzer.sceau.net.SceauNet.init();
        fr.eriniumgroup.skyzer.core.permission.SkyzerPermissions.init();
    }
}
