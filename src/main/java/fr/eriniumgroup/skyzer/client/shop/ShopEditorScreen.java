package fr.eriniumgroup.skyzer.client.shop;

import fr.eriniumgroup.skyzer.client.web.HybridWebScreen;
import fr.eriniumgroup.skyzer.shop.web.ShopEditorMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Éditeur du catalogue : cases réelles (modèle, inventaire), le reste est la page {@code shop_editor}. */
public final class ShopEditorScreen extends HybridWebScreen<ShopEditorMenu> {

    public ShopEditorScreen(ShopEditorMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
    }
}
