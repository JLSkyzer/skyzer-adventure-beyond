package fr.eriniumgroup.skyzer.client.essentials;

import fr.eriniumgroup.skyzer.client.web.HybridWebScreen;
import fr.eriniumgroup.skyzer.essentials.inspect.InvseeMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Inspection d'inventaire : cases réelles, libellés et état de la cible dessinés par la page {@code invsee}. */
public final class InvseeScreen extends HybridWebScreen<InvseeMenu> {

    public InvseeScreen(InvseeMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
    }
}
