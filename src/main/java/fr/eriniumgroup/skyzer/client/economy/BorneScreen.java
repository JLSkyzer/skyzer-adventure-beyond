package fr.eriniumgroup.skyzer.client.economy;

import fr.eriniumgroup.skyzer.client.web.HybridWebScreen;
import fr.eriniumgroup.skyzer.economy.borne.BorneMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Écran de la Borne : cases réelles (dépôt, inventaire), le reste est la page {@code borne}. */
public final class BorneScreen extends HybridWebScreen<BorneMenu> {

    public BorneScreen(BorneMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
    }
}
