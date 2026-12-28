package fr.eriniumgroup.skyzer.messenger.net;

import fr.eriniumgroup.skyzer.core.network.PacketRegistrar;
import fr.eriniumgroup.skyzer.core.network.SkyzerNetwork;
import fr.eriniumgroup.skyzer.economy.Money;
import fr.eriniumgroup.skyzer.shop.OrderLine;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/** Canal « messenger » : trajectoires des Messagers envoyées aux joueurs proches. */
public final class MessengerNet {

    public static final SimpleChannel CHANNEL = SkyzerNetwork.channel("messenger", "1");
    public static final PacketRegistrar PACKETS = new PacketRegistrar(CHANNEL);

    private static volatile Consumer<S2CFlightTracks> clientSink = m -> {};
    private static volatile Consumer<S2CArrival> arrivalSink = m -> {};

    private MessengerNet() {}

    public static void init() {
        PACKETS.toClient(S2CFlightTracks.class, S2CFlightTracks::encode, S2CFlightTracks::decode, m -> clientSink.accept(m));
        PACKETS.toClient(S2CArrival.class, S2CArrival::encode, S2CArrival::decode, m -> arrivalSink.accept(m));
    }

    public static void setArrivalSink(Consumer<S2CArrival> sink) {
        arrivalSink = sink;
    }

    /** Un Messager a déposé une cargaison : une ligne à l'écran de son propriétaire, s'il est là. */
    public static void arrived(MinecraftServer server, UUID owner, Component title, List<ItemStack> goods) {
        ServerPlayer p = server.getPlayerList().getPlayer(owner);
        if (p != null && !goods.isEmpty()) {
            ItemStack first = goods.get(0);
            int n = goods.stream().filter(s -> ItemStack.isSameItemSameTags(s, first)).mapToInt(ItemStack::getCount).sum();
            boolean more = goods.stream().anyMatch(s -> !ItemStack.isSameItemSameTags(s, first));
            send(p, title, Component.literal(n + " × ").append(first.getHoverName()).append(more ? "…" : ""), first);
        }
    }

    /** Un Messager a vendu sa cargaison au Comptoir. */
    public static void arrived(MinecraftServer server, UUID owner, Component title, List<OrderLine> sold, long cents) {
        ServerPlayer p = server.getPlayerList().getPlayer(owner);
        if (p != null) {
            send(p, title, Component.literal("+" + Money.format(cents, Money.locale(p))),
                    new ItemStack(BuiltInRegistries.ITEM.get(sold.get(0).item())));
        }
    }

    private static void send(ServerPlayer p, Component title, Component text, ItemStack icon) {
        PACKETS.send(p, new S2CArrival(Component.Serializer.toJson(title), Component.Serializer.toJson(text), icon.copyWithCount(1)));
    }

    /** Posé par le code client ; sur un serveur, les paquets reçus sont ignorés. */
    public static void setClientSink(Consumer<S2CFlightTracks> sink) {
        clientSink = sink;
    }
}
