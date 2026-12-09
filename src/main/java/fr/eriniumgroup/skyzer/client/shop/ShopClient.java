package fr.eriniumgroup.skyzer.client.shop;

import fr.eriniumgroup.skyzer.shop.ShopContent;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** Branchement client du Comptoir : écran de l'éditeur. */
public final class ShopClient {

    private ShopClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(
                () -> MenuScreens.register(ShopContent.EDITOR_MENU.get(), ShopEditorScreen::new)));
    }
}
