package fr.eriniumgroup.skyzer.client.web.demo;

import fr.eriniumgroup.skyzer.client.web.HybridWebScreen;
import fr.eriniumgroup.skyzer.web.demo.WebTestMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Écran hybride de démonstration : tampon 3 x 3, inventaire et barre sont de vraies cases ; le décor est une page. */
public final class WebTestHybridScreen extends HybridWebScreen<WebTestMenu> {

    public WebTestHybridScreen(WebTestMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
    }
}
