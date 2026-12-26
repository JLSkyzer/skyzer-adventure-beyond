package fr.eriniumgroup.skyzer.chronicles.team;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.crew.CrewConfig;
import fr.eriniumgroup.skyzer.crew.CrewTeamResolver;
import net.minecraftforge.fml.ModList;

import javax.annotation.Nullable;

/** Résolveur courant : Équipages, sinon FTB Teams s'il est chargé, sinon par joueur. */
public final class TeamResolvers {

    private static TeamResolver active = new SoloTeamResolver();
    private static TeamResolver override;

    private TeamResolvers() {}

    public static TeamResolver active() {
        return override != null ? override : active;
    }

    /** Appelé au démarrage du serveur. */
    public static void select() {
        if (CrewConfig.enabled()) {
            active = new CrewTeamResolver();
            return;
        }
        active = new SoloTeamResolver();
        if (ModList.get().isLoaded("ftbteams")) {
            try {
                active = fr.eriniumgroup.skyzer.compat.ftbteams.FtbTeamResolver.create();
            } catch (RuntimeException | LinkageError e) {
                SkyzerBeyond.LOGGER.error("[Chroniques] FTB Teams inutilisable, progression par joueur", e);
            }
        }
    }

    public static void overrideForTest(@Nullable TeamResolver resolver) {
        override = resolver;
    }
}
