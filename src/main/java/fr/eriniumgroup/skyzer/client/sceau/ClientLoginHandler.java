package fr.eriniumgroup.skyzer.client.sceau;

import fr.eriniumgroup.skyzer.client.web.WebAvailability;
import fr.eriniumgroup.skyzer.client.web.WebUnavailableScreen;
import fr.eriniumgroup.skyzer.sceau.login.SceauLoginNet;
import fr.eriniumgroup.skyzer.sceau.login.msg.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraftforge.network.NetworkEvent;

/** Réception des messages du Sceau pendant la connexion (fil réseau) ; l'écran est ouvert sur le fil du jeu. */
public final class ClientLoginHandler implements SceauLoginNet.ClientSide {

    public static void init() {
        SceauLoginNet.client = new ClientLoginHandler();
    }

    @Override
    public void challenge(S2CChallenge m, NetworkEvent.Context ctx) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            if (mc.screen instanceof SceauScreen s) {
                s.update(m, ctx);
                return;
            }
            Screen parent = mc.screen;
            var failure = WebAvailability.failure();
            if (failure != null) {
                mc.setScreen(new WebUnavailableScreen(parent, failure, () -> {
                    ctx.getNetworkManager().disconnect(net.minecraft.network.chat.Component.translatable("skyzer_beyond.sceau.kick.cancelled"));
                    mc.setScreen(new JoinMultiplayerScreen(new TitleScreen()));
                }));
                return;
            }
            mc.setScreen(new SceauScreen(parent, m, ctx));
        });
    }

    @Override
    public void ping(S2CPing m, NetworkEvent.Context ctx) {
        SceauLoginNet.channel().reply(new C2SPong(m.seq), ctx);
    }

    @Override
    public void accepted(S2CAccepted m, NetworkEvent.Context ctx) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            if (mc.screen instanceof SceauScreen s) {
                s.accepted(m.serverSignature);
            }
        });
    }
}
