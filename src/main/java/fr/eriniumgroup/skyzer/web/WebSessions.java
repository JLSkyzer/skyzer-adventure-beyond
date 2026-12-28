package fr.eriniumgroup.skyzer.web;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * L'écran web ouvert par joueur. Posé par {@link WebNet}, retiré par {@code kit:close}, la fermeture du menu ou la
 * déconnexion : le routeur refuse toute action pour un écran que le joueur n'a pas ouvert.
 */
@Mod.EventBusSubscriber(modid = SkyzerBeyond.MOD_ID)
public final class WebSessions {

    private record Session(String screen, @Nullable BlockPos pos) {}

    private static final Map<UUID, Session> SESSIONS = new ConcurrentHashMap<>();

    /** Dernière bourse envoyée à chaque joueur. */
    private static final Map<UUID, String> PURSES = new ConcurrentHashMap<>();

    private WebSessions() {}

    /** Retient cette bourse ; vrai si le joueur ne la connaissait pas. */
    static boolean purseChanged(ServerPlayer p, String text) {
        return !text.equals(PURSES.put(p.getUUID(), text));
    }

    public static void open(ServerPlayer p, String screen, @Nullable BlockPos pos) {
        SESSIONS.put(p.getUUID(), new Session(screen, pos));
    }

    /** Ferme la session si elle porte cet écran. */
    public static void close(ServerPlayer p, String screen) {
        SESSIONS.computeIfPresent(p.getUUID(), (k, s) -> s.screen().equals(screen) ? null : s);
    }

    public static Optional<String> current(ServerPlayer p) {
        Session s = SESSIONS.get(p.getUUID());
        return s == null ? Optional.empty() : Optional.of(s.screen());
    }

    public static Optional<BlockPos> pos(ServerPlayer p) {
        Session s = SESSIONS.get(p.getUUID());
        return s == null ? Optional.empty() : Optional.ofNullable(s.pos());
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent e) {
        SESSIONS.remove(e.getEntity().getUUID());
        PURSES.remove(e.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onContainerClose(PlayerContainerEvent.Close e) {
        if (e.getEntity() instanceof ServerPlayer p) {
            SESSIONS.remove(p.getUUID());
        }
    }
}
