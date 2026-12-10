package fr.eriniumgroup.skyzer.mail.relay;

import fr.eriniumgroup.skyzer.core.network.Guard;
import fr.eriniumgroup.skyzer.core.text.Texts;
import fr.eriniumgroup.skyzer.web.WebNet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;

/** Ouverture de sa propre boîte (bloc, /mail, onglet du livre). */
public final class MailScreens {

    private MailScreens() {}

    public static void open(ServerPlayer p) {
        if (!Guard.realPlayer(p) || !p.isAlive() || p.isSpectator()) {
            return;
        }
        if (!PostalConfig.enabled()) {
            p.sendSystemMessage(Texts.tr("mail.disabled"));
            return;
        }
        WebNet.openMenu(p, new SimpleMenuProvider((id, inv, pl) -> new MailMenu(id, inv, p), Texts.tr("mail.title")),
                buf -> {}, MailMenu.SCREEN, MailWebActions.state(p, null), null);
    }
}
