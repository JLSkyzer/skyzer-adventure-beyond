package fr.eriniumgroup.skyzer.codex;

import fr.eriniumgroup.skyzer.chronicles.model.LocalizedText;
import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.network.PacketRegistrar;
import fr.eriniumgroup.skyzer.core.network.SkyzerNetwork;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/** Canal « codex » : résumé des collections, toast de lecture, état de la récompense de connexion. */
public final class CodexNetwork {

    private static PacketRegistrar packets;

    private CodexNetwork() {}

    public record CatalogPacket(Map<String, CodexIndex.Entry> entries) {

        static void encode(CatalogPacket m, FriendlyByteBuf b) {
            b.writeVarInt(m.entries.size());
            m.entries.forEach((id, e) -> {
                b.writeUtf(id, 48);
                b.writeUtf(e.title().key().orElse(""), 256);
                b.writeVarInt(e.title().byLocale().size());
                e.title().byLocale().forEach((locale, text) -> {
                    b.writeUtf(locale, 32);
                    b.writeUtf(text, 256);
                });
                b.writeEnum(e.theme());
                b.writeVarInt(e.total());
            });
        }

        static CatalogPacket decode(FriendlyByteBuf b) {
            int n = Math.min(b.readVarInt(), CodexCollections.MAX_COLLECTIONS);
            Map<String, CodexIndex.Entry> out = new LinkedHashMap<>();
            for (int i = 0; i < n; i++) {
                String id = b.readUtf(48);
                String key = b.readUtf(256);
                int languages = b.readVarInt();
                Map<String, String> byLocale = new LinkedHashMap<>();
                for (int j = 0; j < languages; j++) {
                    byLocale.put(b.readUtf(32), b.readUtf(256));
                }
                LocalizedText title = new LocalizedText(key.isEmpty() ? Optional.empty() : Optional.of(key), byLocale);
                CodexTheme theme = b.readEnum(CodexTheme.class);
                out.put(id, new CodexIndex.Entry(title, theme, b.readVarInt()));
            }
            return new CatalogPacket(out);
        }
    }

    public record ToastPacket(Component subtitle, ItemStack icon) {

        static void encode(ToastPacket m, FriendlyByteBuf b) {
            b.writeComponent(m.subtitle);
            b.writeItem(m.icon);
        }

        static ToastPacket decode(FriendlyByteBuf b) {
            return new ToastPacket(b.readComponent(), b.readItem());
        }
    }

    /** {@code millisToReset} : temps avant le prochain jour, pour que l'Autel se rallume sans nouveau paquet. */
    public record DailyStatusPacket(boolean claimable, long millisToReset, boolean toast) {

        static void encode(DailyStatusPacket m, FriendlyByteBuf b) {
            b.writeBoolean(m.claimable);
            b.writeVarLong(m.millisToReset);
            b.writeBoolean(m.toast);
        }

        static DailyStatusPacket decode(FriendlyByteBuf b) {
            return new DailyStatusPacket(b.readBoolean(), b.readVarLong(), b.readBoolean());
        }
    }

    public static void init() {
        packets = new PacketRegistrar(SkyzerNetwork.channel("codex", "1"));
        packets.toClient(CatalogPacket.class, CatalogPacket::encode, CatalogPacket::decode,
                m -> fr.eriniumgroup.skyzer.client.codex.CodexClientPackets.catalog(m));
        packets.toClient(ToastPacket.class, ToastPacket::encode, ToastPacket::decode,
                m -> fr.eriniumgroup.skyzer.client.codex.CodexClientPackets.toast(m));
        packets.toClient(DailyStatusPacket.class, DailyStatusPacket::encode, DailyStatusPacket::decode,
                m -> fr.eriniumgroup.skyzer.client.codex.CodexClientPackets.daily(m));
    }

    public static void catalog(ServerPlayer p) {
        if (Guard.realPlayer(p)) {
            packets.send(p, new CatalogPacket(CodexIndex.ofLoaded()));
        }
    }

    public static void catalogAll(MinecraftServer server) {
        server.getPlayerList().getPlayers().forEach(CodexNetwork::catalog);
    }

    public static void toast(ServerPlayer p, Component subtitle, ItemStack icon) {
        packets.send(p, new ToastPacket(subtitle, icon));
    }

    public static void dailyStatus(ServerPlayer p, boolean claimable, long millisToReset, boolean toast) {
        packets.send(p, new DailyStatusPacket(claimable, millisToReset, toast));
    }
}
