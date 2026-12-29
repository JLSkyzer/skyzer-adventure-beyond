package fr.eriniumgroup.skyzer.gametest;

import com.mojang.authlib.GameProfile;
import fr.eriniumgroup.skyzer.SkyzerBeyond;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.AttributeKey;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.ServerOpListEntry;
import net.minecraft.network.protocol.Packet;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Joueurs réels pour les GameTests : {@code makeMockServerPlayerInLevel} échoue sous Forge 47 faute de canal réseau,
 * on branche donc un {@link EmbeddedChannel} et la version réseau FML3.
 */
@GameTestHolder(SkyzerBeyond.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TestPlayers {

    private static final List<ServerPlayer> JOINED = new CopyOnWriteArrayList<>();
    private static final AttributeKey<String> FML_NETVERSION = AttributeKey.valueOf("fml:netversion");

    private TestPlayers() {}

    /** UUID du mode offline, identique à celui d'un serveur {@code online-mode=false}. */
    public static UUID offlineUuid(String name) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
    }

    /** Le kit de départ (donné à l'entrée réelle) fausse les soldes des tests : coupé sauf demande. */
    public static boolean starterKit = false;
    /** Même chose pour le livre des Chroniques. */
    public static boolean starterBook = false;

    public static ServerPlayer join(GameTestHelper h, String name) {
        // le kit et le livre sont marqués comme déjà donnés : changer la configuration le temps de l'entrée ne tient
        // pas, elle est enregistrée à chaque écriture puis relue par un autre fil, qui peut rétablir l'ancienne valeur
        MinecraftServer server = h.getLevel().getServer();
        UUID id = offlineUuid(name);
        String kit = fr.eriniumgroup.skyzer.essentials.EssentialsConfig.STARTER_KIT.get();
        if (!starterKit && !kit.isEmpty()) {
            fr.eriniumgroup.skyzer.essentials.kit.KitService.get(server).markClaimed(id, kit);
        }
        if (!starterBook) {
            fr.eriniumgroup.skyzer.chronicles.ChroniclesService.get(server).data().starterBookGiven.add(id);
        }
        return joinInner(h, name);
    }

    private static ServerPlayer joinInner(GameTestHelper h, String name) {
        MinecraftServer server = h.getLevel().getServer();
        ServerLevel level = h.getLevel();
        ServerPlayer p = new ServerPlayer(server, level, new GameProfile(offlineUuid(name), name));
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        EmbeddedChannel channel = new EmbeddedChannel(connection);
        channel.attr(FML_NETVERSION).set("FML3");
        server.getPlayerList().placeNewPlayer(connection, p);
        if (!starterKit && !starterBook) {
            // d'autres mods peuvent donner des objets à l'entrée (vu sur le pack) : les essais partent d'un inventaire vide
            p.getInventory().clearContent();
        }
        JOINED.add(p);
        BlockPos at = h.absolutePos(new BlockPos(1, 2, 1));
        p.teleportTo(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        return p;
    }

    /** Niveau d'opérateur 2 (staff), avec renvoi du niveau au joueur. */
    public static void op(ServerPlayer p) {
        MinecraftServer server = p.server;
        server.getPlayerList().getOps().add(new ServerOpListEntry(p.getGameProfile(), 2, false));
        server.getPlayerList().sendPlayerPermissionLevel(p);
    }

    public static void leave(ServerPlayer p) {
        JOINED.remove(p);
        if (p.connection != null && p.server.getPlayerList().getPlayer(p.getUUID()) == p) {
            p.server.getPlayerList().remove(p);
        }
        p.server.getPlayerList().getOps().remove(p.getGameProfile());
    }

    /** Ce que les pages de ce joueur ont reçu depuis la dernière lecture, en texte brut. */
    public static String webTraffic(ServerPlayer p) {
        StringBuilder out = new StringBuilder();
        Object o;
        while (p.connection != null && p.connection.connection.channel() instanceof EmbeddedChannel ch && (o = ch.readOutbound()) != null) {
            if (o instanceof ClientboundCustomPayloadPacket c && c.getIdentifier().equals(SkyzerBeyond.id("web"))) {
                out.append(c.getData().toString(StandardCharsets.UTF_8)).append('\n');
            }
        }
        return out.toString();
    }

    /** Messages système reçus par le joueur (contenu des paquets de chat système), dans l'ordre. */
    public static List<Component> systemMessages(ServerPlayer p) {
        List<Component> out = new ArrayList<>();
        if (p.connection == null || !(p.connection.connection.channel() instanceof EmbeddedChannel ch)) {
            return out;
        }
        Object o;
        while ((o = ch.readOutbound()) != null) {
            if (o instanceof ClientboundSystemChatPacket sc) {
                out.add(sc.content());
            }
        }
        return out;
    }

    @AfterBatch(batch = "defaultBatch")
    public static void leaveAll(ServerLevel level) {
        for (ServerPlayer p : new ArrayList<>(JOINED)) {
            leave(p);
        }
    }

    /** Distance utilitaire pour les tests. */
    public static Vec3 pos(ServerPlayer p) {
        return p.position();
    }

    @SuppressWarnings("unused")
    private static void unused(Packet<?> p) {}
}
