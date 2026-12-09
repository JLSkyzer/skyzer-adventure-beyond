package fr.eriniumgroup.skyzer.sceau.login;

import io.netty.util.AttributeKey;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.login.ClientboundLoginDisconnectPacket;

import java.util.concurrent.TimeUnit;

/** Refus pendant la connexion : message, lecture coupée, fermeture différée (le client a le temps de l'afficher). */
public final class LoginRefusal {

    private static final AttributeKey<Boolean> REFUSED = AttributeKey.valueOf("skyzer_sceau_refused");

    private LoginRefusal() {}

    public static void refuse(Connection c, Component reason) {
        if (c.channel() == null || c.channel().attr(REFUSED).getAndSet(true) != null) {
            return;
        }
        c.send(new ClientboundLoginDisconnectPacket(reason));
        c.setReadOnly();
        c.channel().eventLoop().schedule(() -> c.disconnect(reason), 2, TimeUnit.SECONDS);
    }
}
