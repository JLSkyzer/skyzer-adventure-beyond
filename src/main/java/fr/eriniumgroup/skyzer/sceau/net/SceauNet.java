package fr.eriniumgroup.skyzer.sceau.net;

import fr.eriniumgroup.skyzer.core.network.PacketRegistrar;
import fr.eriniumgroup.skyzer.core.network.SkyzerNetwork;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.sceau.SceauAuthenticatedEvent;
import fr.eriniumgroup.skyzer.sceau.SceauState;
import fr.eriniumgroup.skyzer.sceau.net.Msgs.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

import java.util.function.Consumer;

/** Canal {@code sceau} (phase de jeu). Les récepteurs côté client sont posés par {@code ClientSceau}. */
@Mod.EventBusSubscriber(modid = fr.eriniumgroup.skyzer.SkyzerBeyond.MOD_ID)
public final class SceauNet {

    private static PacketRegistrar reg;

    /** Récepteurs client (interface : le code client s'y branche sans que cette classe le nomme). */
    public static volatile Consumer<S2CSceauStatus> onStatus = m -> {};
    public static volatile Consumer<S2CChangeChallenge> onChallenge = m -> {};
    public static volatile Consumer<S2CChangeResult> onResult = m -> {};

    private SceauNet() {}

    public static synchronized void init() {
        if (reg != null) {
            return;
        }
        reg = new PacketRegistrar(SkyzerNetwork.channel("sceau", "1"));
        reg.toClient(S2CSceauStatus.class, S2CSceauStatus::encode, S2CSceauStatus::decode, m -> onStatus.accept(m));
        reg.toClient(S2CChangeChallenge.class, S2CChangeChallenge::encode, S2CChangeChallenge::decode, m -> onChallenge.accept(m));
        reg.toClient(S2CChangeResult.class, S2CChangeResult::encode, S2CChangeResult::decode, m -> onResult.accept(m));
        reg.toServer(C2SChange.class, C2SChange::encode, C2SChange::decode, SceauNet::onChange);
    }

    public static void sendToServer(Object m) {
        reg.sendToServer(m);
    }

    /** Démarre un changement (commande {@code /sceau password}) ; faux si le Sceau ne s'applique pas à ce joueur. */
    public static boolean beginChange(ServerPlayer p) {
        var ch = ChangeService.begin(p, "", System.currentTimeMillis());
        ch.ifPresent(c -> reg.send(p, c));
        return ch.isPresent();
    }

    private static void onChange(C2SChange m, ServerPlayer p) {
        var out = ChangeService.handle(p, SceauState.ipOf(p.connection.connection), m, System.currentTimeMillis());
        reg.send(p, out.result());
        if (out.tooMany()) {
            p.connection.disconnect(Texts.tr("sceau.kick.too_many_attempts"));
        } else if (!out.result().ok()) {
            ChangeService.begin(p, out.result().key(), System.currentTimeMillis()).ifPresent(c -> reg.send(p, c));
        }
    }

    @SubscribeEvent
    public static void onAuthenticated(SceauAuthenticatedEvent e) {
        if (reg != null) {
            reg.send(e.getPlayer(), new S2CSceauStatus(e.sceauActive()));
        }
    }
}
