package fr.eriniumgroup.skyzer.screens.debug;

import fr.eriniumgroup.skyzer.core.network.PacketRegistrar;
import fr.eriniumgroup.skyzer.core.network.SkyzerNetwork;
import fr.eriniumgroup.skyzer.screens.ScreensServerConfig;
import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Le paquet « résumé F3 » : le client demande, le serveur répond s'il le veut bien (réglage) et pas plus d'une fois
 * toutes les {@value #MIN_TICKS} ticks par joueur. Le serveur ne répond qu'avec les données du demandeur.
 */
public final class DebugSummaryNet {

    public static final int MIN_TICKS = 10;

    public record Request() {}

    public record Reply(DebugSummary summary) {}

    private static final Map<UUID, Integer> LAST = new ConcurrentHashMap<>();
    private static PacketRegistrar packets;
    private static volatile Consumer<DebugSummary> clientSink = s -> {};

    private DebugSummaryNet() {}

    public static void init() {
        packets = new PacketRegistrar(SkyzerNetwork.channel("screens", "1"));
        packets.toServer(Request.class, (m, b) -> {}, b -> new Request(), (m, p) -> handle(p));
        packets.toClient(Reply.class, (m, b) -> m.summary().encode(b), b -> new Reply(DebugSummary.decode(b)),
                m -> clientSink.accept(m.summary()));
    }

    /** Posé par le code client ; sur un serveur la réponse n'a pas de lecteur. */
    public static void setClientSink(Consumer<DebugSummary> sink) {
        clientSink = sink;
    }

    public static void requestFromClient() {
        packets.sendToServer(new Request());
    }

    /** Vrai si une réponse est partie. */
    public static boolean handle(ServerPlayer p) {
        if (!ScreensServerConfig.servesSummary()) {
            return false;
        }
        int now = p.server.getTickCount();
        Integer last = LAST.get(p.getUUID());
        if (last != null && now >= last && now - last < MIN_TICKS) {
            return false;
        }
        LAST.put(p.getUUID(), now);
        packets.send(p, new Reply(DebugSummaryProviders.build(p)));
        return true;
    }

    public static void forget(UUID player) {
        LAST.remove(player);
    }
}
