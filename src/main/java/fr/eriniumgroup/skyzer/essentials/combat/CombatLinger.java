package fr.eriniumgroup.skyzer.essentials.combat;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.essentials.EssentialsConfig;
import fr.eriniumgroup.skyzer.mixin.ConnectionQueueAccessor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Quitter le jeu en plein combat : le personnage reste dans le monde, on peut encore le tuer. C'est le vrai joueur
 * du serveur dont on retarde le départ : sa mort lâche ses objets comme d'habitude, quel que soit le mod qui les range.
 */
public final class CombatLinger {

    private static final double WARN_RADIUS = 64;

    private record Ghost(ServerPlayer player, long until, Component reason) {}

    private static final Map<UUID, Ghost> GHOSTS = new LinkedHashMap<>();
    private static boolean leaving;

    private CombatLinger() {}

    /** Fin de la connexion. Vrai : le départ est retardé. Une expulsion par le staff n'est pas une fuite. */
    public static boolean keep(ServerPlayer p, Component reason) {
        MinecraftServer server = p.server;
        if (leaving || server == null || !server.isSameThread() || !server.isRunning()) {
            return false;
        }
        if (GHOSTS.containsKey(p.getUUID())) {
            return true;
        }
        int seconds = EssentialsConfig.COMBAT_LOGOUT_SECONDS.get();
        boolean own = reason.getContents() instanceof TranslatableContents t && t.getKey().startsWith("disconnect.");
        if (seconds <= 0 || !own || p.isDeadOrDying() || p.isCreative() || p.isSpectator() || !CombatTag.holds(p)
                || server.getPlayerList().getPlayer(p.getUUID()) != p) {
            return false;
        }
        p.doCloseContainer();
        p.stopRiding();
        GHOSTS.put(p.getUUID(), new Ghost(p, server.getTickCount() + seconds * 20L, reason));
        SkyzerBeyond.LOGGER.info("[skyzer_beyond] {} left during a fight, body kept for {} s", p.getGameProfile().getName(), seconds);
        for (ServerPlayer o : server.getPlayerList().getPlayers()) {
            if (o != p && o.level() == p.level() && o.distanceToSqr(p) < WARN_RADIUS * WARN_RADIUS) {
                o.sendSystemMessage(Texts.tr("essentials.combat.left", p.getGameProfile().getName(), seconds));
            }
        }
        return true;
    }

    public static boolean isGhost(ServerPlayer p) {
        Ghost g = GHOSTS.get(p.getUUID());
        return g != null && g.player() == p;
    }

    /** Retour du joueur ou expulsion : le départ retardé se fait maintenant. */
    public static boolean release(ServerPlayer p) {
        if (leaving || p.server == null || !p.server.isSameThread() || !isGhost(p)) {
            return false;
        }
        leave(GHOSTS.get(p.getUUID()));
        return true;
    }

    private static void leave(Ghost g) {
        GHOSTS.remove(g.player().getUUID());
        leaving = true;
        try {
            g.player().connection.onDisconnect(g.reason());
        } finally {
            leaving = false;
        }
    }

    public static void tick(MinecraftServer server) {
        for (Ghost g : new ArrayList<>(GHOSTS.values())) {
            ServerPlayer p = g.player();
            // plus personne ne lit ces paquets : la file de la connexion fermée grossirait
            ((ConnectionQueueAccessor) p.connection.connection).skyzer$queue().clear();
            if (p.isDeadOrDying() || server.getTickCount() >= g.until()) {
                leave(g);
                continue;
            }
            // d'ordinaire appelé par la connexion : gravité, feu, poison
            p.xo = p.getX();
            p.yo = p.getY();
            p.zo = p.getZ();
            p.doTick();
        }
    }

    public static void releaseAll() {
        new ArrayList<>(GHOSTS.values()).forEach(CombatLinger::leave);
    }
}
