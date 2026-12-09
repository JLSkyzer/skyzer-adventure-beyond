package fr.eriniumgroup.skyzer.mail;

import net.minecraftforge.eventbus.api.IEventBus;

/** Branchement du Relais postal (cœur : aucun registre ici ; le bloc et l'écran viennent avec M6). */
public final class MailSetup {

    private MailSetup() {}

    public static void init(IEventBus modBus) {
        // Les abonnements d'événements sont déclarés par @Mod.EventBusSubscriber (MailEvents).
    }
}
