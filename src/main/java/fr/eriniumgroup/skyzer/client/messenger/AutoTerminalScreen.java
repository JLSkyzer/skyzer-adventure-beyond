package fr.eriniumgroup.skyzer.client.messenger;

import fr.eriniumgroup.skyzer.client.web.HybridWebScreen;
import fr.eriniumgroup.skyzer.messenger.auto.AutoTerminalMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Terminaux automatiques : cases réelles (tampon, améliorations, inventaire), le reste est la page. */
public final class AutoTerminalScreen extends HybridWebScreen<AutoTerminalMenu> {

    public AutoTerminalScreen(AutoTerminalMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
    }
}
