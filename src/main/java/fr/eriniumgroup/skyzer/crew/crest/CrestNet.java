package fr.eriniumgroup.skyzer.crew.crest;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.network.PacketRegistrar;
import fr.eriniumgroup.skyzer.core.network.SkyzerNetwork;
import fr.eriniumgroup.skyzer.crew.Crest;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.io.IOException;

/** Envoie aux clients les dessins ajoutés par le serveur : à la connexion, puis à chaque relecture du dossier. */
public final class CrestNet {

    private static final int MAX_PACKET = 512 * 1024;

    public record Clear() {}

    public record Art(CrestLibrary.Kind kind, String name, byte[] png) {}

    private static PacketRegistrar packets;
    private static volatile Runnable changed = () -> {};

    private CrestNet() {}

    public static void init() {
        packets = new PacketRegistrar(SkyzerNetwork.channel("crests", "1"));
        packets.toClient(Clear.class, (m, b) -> {}, b -> new Clear(), m -> {
            CrestLibrary.CLIENT.clear();
            changed.run();
        });
        packets.toClient(Art.class, (m, b) -> {
            b.writeEnum(m.kind());
            b.writeUtf(m.name(), 32);
            b.writeByteArray(m.png());
        }, b -> new Art(b.readEnum(CrestLibrary.Kind.class), b.readUtf(32), b.readByteArray(MAX_PACKET)), CrestNet::receive);
    }

    /** Posé par le client : les images déjà peintes sont à refaire. */
    public static void onChanged(Runnable r) {
        changed = r;
    }

    private static void receive(Art m) {
        if (!Crest.validName(m.name())) {
            return;
        }
        try {
            CrestLibrary.CLIENT.put(new CrestLibrary.Added(m.kind(), m.name(), CrestMask.readNormalized(m.png())));
            changed.run();
        } catch (IOException e) {
            SkyzerBeyond.LOGGER.warn("[Crews] crest drawing {} from the server is unreadable", m.name(), e);
        }
    }

    public static void send(ServerPlayer p) {
        packets.send(p, new Clear());
        for (CrestLibrary.Added a : CrestLibrary.SERVER.added()) {
            packets.send(p, new Art(a.kind(), a.name(), a.mask().png()));
        }
    }

    public static void sendAll(MinecraftServer server) {
        server.getPlayerList().getPlayers().forEach(CrestNet::send);
    }
}
