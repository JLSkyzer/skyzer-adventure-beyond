package fr.eriniumgroup.skyzer.sceau.login;

import fr.eriniumgroup.skyzer.SkyzerBeyond;
import fr.eriniumgroup.skyzer.core.network.SkyzerNetwork;
import fr.eriniumgroup.skyzer.sceau.login.msg.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.BiConsumer;
import java.util.function.Supplier;

/** Canal de la phase de connexion (Sceau). Les gestionnaires clients sont posés par {@code ClientLoginHandler}. */
public final class SceauLoginNet {

    public static final ResourceLocation CHANNEL = SkyzerBeyond.id("sceau_login");
    private static SimpleChannel channel;

    /** Gestionnaires côté client, posés à l'initialisation client (référence par interface : pas de classe client ici). */
    public static volatile ClientSide client = new ClientSide() {};

    public interface ClientSide {
        default void challenge(S2CChallenge m, NetworkEvent.Context ctx) {}

        default void ping(S2CPing m, NetworkEvent.Context ctx) {}

        default void accepted(S2CAccepted m, NetworkEvent.Context ctx) {}
    }

    private SceauLoginNet() {}

    public static synchronized SimpleChannel channel() {
        if (channel == null) {
            throw new IllegalStateException("Sceau channel not initialized");
        }
        return channel;
    }

    private static <M extends LoginMsg> void reg(int id, Class<M> c, BiConsumer<M, net.minecraft.network.FriendlyByteBuf> enc,
                                                 java.util.function.Function<net.minecraft.network.FriendlyByteBuf, M> dec,
                                                 NetworkDirection dir, BiConsumer<M, Supplier<NetworkEvent.Context>> handler) {
        channel.messageBuilder(c, id, dir).encoder(enc).decoder(dec)
                .loginIndex(LoginMsg::getAsInt, (m, i) -> m.setLoginIndex(i))
                .consumerNetworkThread((M m, Supplier<NetworkEvent.Context> ctx) -> {
                    handler.accept(m, ctx);
                    ctx.get().setPacketHandled(true);
                }).add();
    }

    public static synchronized void init() {
        if (channel != null) {
            return;
        }
        channel = SkyzerNetwork.channel("sceau_login", "2");
        reg(0, S2CChallenge.class, S2CChallenge::encode, S2CChallenge::decode, NetworkDirection.LOGIN_TO_CLIENT,
                (m, c) -> client.challenge(m, c.get()));
        reg(1, S2CPing.class, S2CPing::encode, S2CPing::decode, NetworkDirection.LOGIN_TO_CLIENT,
                (m, c) -> client.ping(m, c.get()));
        reg(2, S2CAccepted.class, S2CAccepted::encode, S2CAccepted::decode, NetworkDirection.LOGIN_TO_CLIENT,
                (m, c) -> client.accepted(m, c.get()));
        reg(3, C2SLoginProof.class, C2SLoginProof::encode, C2SLoginProof::decode, NetworkDirection.LOGIN_TO_SERVER,
                (m, c) -> PendingLogins.get().onProof(c.get().getNetworkManager(), m));
        reg(4, C2SRegister.class, C2SRegister::encode, C2SRegister::decode, NetworkDirection.LOGIN_TO_SERVER,
                (m, c) -> PendingLogins.get().onRegister(c.get().getNetworkManager(), m));
        reg(5, C2SPong.class, C2SPong::encode, C2SPong::decode, NetworkDirection.LOGIN_TO_SERVER,
                (m, c) -> PendingLogins.get().onPong(c.get().getNetworkManager(), m));
    }
}
