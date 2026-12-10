package fr.eriniumgroup.skyzer.client.exchange;

import fr.eriniumgroup.skyzer.client.web.HybridWebScreen;
import fr.eriniumgroup.skyzer.exchange.trade.TradeMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** Échange : vraies cases, tout le reste dans la page {@code trade}. */
public final class TradeScreen extends HybridWebScreen<TradeMenu> {

    public TradeScreen(TradeMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
    }
}
