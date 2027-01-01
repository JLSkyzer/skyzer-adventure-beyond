package fr.eriniumgroup.skyzer.web;

import fr.eriniumgroup.skyzer.web.packet.S2CWebOpen;
import fr.eriniumgroup.skyzer.web.packet.S2CWebPart;
import fr.eriniumgroup.skyzer.web.packet.S2CWebPatch;
import fr.eriniumgroup.skyzer.web.packet.S2CWebState;

/**
 * Point de réception côté client, posé par le code client au démarrage ({@link WebSetup#setClientSink}) : le code
 * commun ne nomme jamais une classe client.
 */
public interface WebClientSink {
    void open(S2CWebOpen m);

    void state(S2CWebState m);

    void patch(S2CWebPatch m);

    void close(String screen);

    /** Début d'un état en morceaux ; la fin vient avec l'un des paquets ci-dessus. */
    default void part(S2CWebPart m) {}

    default void purse(String text) {}

    default void refused(String screen, String why) {}
}
