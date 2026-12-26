package fr.eriniumgroup.skyzer.core.network;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Enregistre les paquets d'un canal avec un index croissant. Les montants et quantités ne passent jamais par une
 * {@code DataSlot} : toujours par un paquet validé côté serveur par {@link Guard}.
 */
public final class PacketRegistrar {

    private final SimpleChannel channel;
    private int index;

    public PacketRegistrar(SimpleChannel channel) {
        this.channel = channel;
    }

    public <M> void toServer(Class<M> type, BiConsumer<M, FriendlyByteBuf> enc, Function<FriendlyByteBuf, M> dec,
                             BiConsumer<M, ServerPlayer> handler) {
        channel.messageBuilder(type, index++, NetworkDirection.PLAY_TO_SERVER)
                .encoder(enc)
                .decoder(dec)
                .consumerMainThread((msg, ctxSupplier) -> {
                    var ctx = ctxSupplier.get();
                    ServerPlayer sender = ctx.getSender();
                    if (sender != null && Guard.realPlayer(sender)) {
                        try {
                            handler.accept(msg, sender);
                        } catch (RuntimeException e) {
                            SkyzerBeyond.LOGGER.warn("[skyzer_beyond] packet {} from {} refused", type.getSimpleName(),
                                    sender.getGameProfile().getName(), e);
                        }
                    }
                    ctx.setPacketHandled(true);
                })
                .add();
    }

    public <M> void toClient(Class<M> type, BiConsumer<M, FriendlyByteBuf> enc, Function<FriendlyByteBuf, M> dec,
                             Consumer<M> handler) {
        channel.messageBuilder(type, index++, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(enc)
                .decoder(dec)
                .consumerMainThread((msg, ctxSupplier) -> {
                    var ctx = ctxSupplier.get();
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> handler.accept(msg));
                    ctx.setPacketHandled(true);
                })
                .add();
    }

    public void send(ServerPlayer p, Object msg) {
        channel.send(PacketDistributor.PLAYER.with(() -> p), msg);
    }

    public void sendToServer(Object msg) {
        channel.sendToServer(msg);
    }
}
