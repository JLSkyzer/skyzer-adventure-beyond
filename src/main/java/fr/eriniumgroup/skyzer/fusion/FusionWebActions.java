package fr.eriniumgroup.skyzer.fusion;

import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.web.WebActionRouter;
import fr.eriniumgroup.skyzer.web.WebNet;
import fr.eriniumgroup.skyzer.web.WebSessions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;
import java.util.function.Consumer;

/** Actions de la page de la Fusion ; la position est celle de la session serveur, jamais celle de la page. */
public final class FusionWebActions {

    public static final String SCREEN = "fusion";

    private FusionWebActions() {}

    public static void register() {
        WebActionRouter.register(SCREEN, "toggle_pause", (p, in) -> on(p, FusionCoreBlockEntity::togglePause));
        WebActionRouter.register(SCREEN, "abandon", (p, in) -> on(p, FusionCoreBlockEntity::abandon));
    }

    public static void togglePause(ServerPlayer p) {
        on(p, FusionCoreBlockEntity::togglePause);
    }

    private static void on(ServerPlayer p, Consumer<FusionCoreBlockEntity> action) {
        Optional<BlockPos> pos = WebSessions.pos(p);
        if (!Guard.realPlayer(p) || p.isSpectator() || !(p.containerMenu instanceof FusionMenu m)
                || pos.isEmpty() || !pos.get().equals(m.pos()) || !m.stillValid(p)
                || !(p.level().getBlockEntity(m.pos()) instanceof FusionCoreBlockEntity core)) {
            return;
        }
        action.accept(core);
        WebNet.push(p, SCREEN, FusionState.of(core));
    }
}
