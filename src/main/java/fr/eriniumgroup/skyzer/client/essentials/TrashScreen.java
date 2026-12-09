package fr.eriniumgroup.skyzer.client.essentials;

import fr.eriniumgroup.skyzer.client.web.HybridWebScreen;
import fr.eriniumgroup.skyzer.essentials.util.TrashMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Corbeille : cases réelles, avertissement dessiné par la page {@code trash}. */
public final class TrashScreen extends HybridWebScreen<TrashMenu> {

    public TrashScreen(TrashMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
    }
}
