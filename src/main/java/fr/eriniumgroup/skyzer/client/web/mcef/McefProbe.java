package fr.eriniumgroup.skyzer.client.web.mcef;

import fr.eriniumgroup.mcef.client.MCEF;

/** Seul accès de {@code WebAvailability} à MCEF ; appelé seulement une fois {@code isLoaded("erinium_mcef")} vérifié. */
public final class McefProbe {

    private McefProbe() {}

    public static boolean initialized() {
        try {
            return MCEF.isInitialized();
        } catch (LinkageError e) {
            return false;
        }
    }
}
