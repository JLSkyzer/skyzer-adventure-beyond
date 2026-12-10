package fr.eriniumgroup.skyzer.client.fusion;

import fr.eriniumgroup.skyzer.client.web.HybridWebScreen;
import fr.eriniumgroup.skyzer.fusion.FusionMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Écran du noyau de Fusion : cases réelles, le reste est la page {@code fusion}. */
public final class FusionScreen extends HybridWebScreen<FusionMenu> {

    public FusionScreen(FusionMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
    }
}
