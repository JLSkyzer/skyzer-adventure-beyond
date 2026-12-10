package fr.eriniumgroup.skyzer.fusion;

import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebSessions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

/** Actions de la page de la Fusion ; la position est celle de la session serveur, jamais celle de la page. */
public final class FusionWebActions {

    public static final String SCREEN = "fusion";

    private FusionWebActions() {}

    public static void register() {
        WebActionRouter.register(SCREEN, "toggle_pause", (p, in) -> togglePause(p));
    }

    public static void togglePause(ServerPlayer p) {
        Optional<BlockPos> pos = WebSessions.pos(p);
        if (!Guard.realPlayer(p) || p.isSpectator() || !(p.containerMenu instanceof FusionMenu m)
                || pos.isEmpty() || !pos.get().equals(m.pos()) || !m.stillValid(p)
                || !(p.level().getBlockEntity(m.pos()) instanceof FusionCoreBlockEntity core)) {
            return;
        }
        core.togglePause();
        WebNet.push(p, SCREEN, FusionState.of(core));
    }
}
