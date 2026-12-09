package fr.eriniumgroup.skyzer.client.messenger;

import fr.eriniumgroup.skyzer.client.web.HybridWebScreen;
import fr.eriniumgroup.skyzer.messenger.terminal.TerminalMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Terminaux de Messager : cases réelles (tampon, inventaire), le reste est la page {@code terminal_commande} ou {@code shipping_terminal}. */
public final class TerminalScreen extends HybridWebScreen<TerminalMenu> {

    public TerminalScreen(TerminalMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
    }
}
