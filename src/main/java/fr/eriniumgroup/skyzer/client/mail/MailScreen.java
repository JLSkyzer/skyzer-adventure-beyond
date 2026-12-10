package fr.eriniumgroup.skyzer.client.mail;

import fr.eriniumgroup.skyzer.client.web.HybridWebScreen;
import fr.eriniumgroup.skyzer.mail.relay.MailMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Relais postal : pièces jointes et inventaire en vraies cases, le reste dans la page {@code mail}. */
public final class MailScreen extends HybridWebScreen<MailMenu> {

    public MailScreen(MailMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
    }
}
