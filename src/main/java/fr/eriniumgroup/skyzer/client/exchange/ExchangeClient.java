package fr.eriniumgroup.skyzer.client.exchange;

import fr.eriniumgroup.skyzer.client.web.WebScreenRegistry;
import fr.eriniumgroup.skyzer.exchange.ExchangeContent;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

/** Branchement client des échanges. */
public final class ExchangeClient {

    private ExchangeClient() {}

    public static void init(IEventBus modBus) {
        WebScreenRegistry.register("etals", ItemSearchScreen::new);
        WebScreenRegistry.register("orders", ItemSearchScreen::new);
        modBus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(
                () -> MenuScreens.register(ExchangeContent.TRADE_MENU.get(), TradeScreen::new)));
    }
}
