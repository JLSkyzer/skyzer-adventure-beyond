package fr.eriniumgroup.skyzer.client.web;

import fr.eriniumgroup.skyzer.client.web.mcef.McefProbe;
import net.minecraftforge.fml.ModList;

import javax.annotation.Nullable;

/**
 * MCEF est-il là et prêt ? La classe de {@code client/web/mcef/} n'est touchée qu'après {@code isLoaded("erinium_mcef")}.
 * Propriété de développement {@code skyzer_beyond.web.forceUnavailable=true} : le navigateur est dit absent.
 */
public final class WebAvailability {

    private static final String FORCE = "skyzer_beyond.web.forceUnavailable";

    private WebAvailability() {}

    public static boolean isReady() {
        return failure() == null;
    }

    /** {@code ABSENT}, {@code NOT_INITIALIZED}, ou {@code null} si le navigateur est prêt. */
    @Nullable
    public static WebFailure failure() {
        if (Boolean.getBoolean(FORCE) || !ModList.get().isLoaded("erinium_mcef")) {
            return WebFailure.ABSENT;
        }
        return McefProbe.initialized() ? null : WebFailure.NOT_INITIALIZED;
    }
}
