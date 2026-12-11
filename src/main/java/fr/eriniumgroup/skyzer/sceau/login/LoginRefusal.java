package fr.eriniumgroup.skyzer.sceau.login;

import io.netty.util.AttributeKey;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.login.ClientboundLoginDisconnectPacket;

import java.util.concurrent.TimeUnit;

/**
 * Refus pendant la connexion : message, lecture coupée, fermeture différée (le client a le temps de l'afficher).
 * L'appelant ne doit jamais compléter la négociation Forge d'une connexion refusée : le serveur ferait entrer le
 * joueur pendant ces deux secondes, en éjectant au passage le joueur connecté sous le même pseudo.
 */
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
