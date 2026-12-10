package fr.eriniumgroup.skyzer.compat.ftbteams;

import dev.ftb.mods.ftbteams.api.event.TeamEvent;
import fr.eriniumgroup.skyzer.chronicles.ChroniclesService;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.server.ServerLifecycleHooks;

/** Un joueur change d'équipe : son livre est resynchronisé. */
public final class FtbTeamEvents {

    private static boolean registered;

    private FtbTeamEvents() {}

    public static synchronized void register() {
        if (registered) {
            return;
        }
        registered = true;
        TeamEvent.PLAYER_CHANGED.register(event -> {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server != null) {
                // après la fin de l'événement : le gestionnaire d'équipes est alors à jour
                server.tell(new net.minecraft.server.TickTask(server.getTickCount(),
                        () -> ChroniclesService.get(server).onTeamChanged(event.getPlayerId())));
            }
        });
    }
}
