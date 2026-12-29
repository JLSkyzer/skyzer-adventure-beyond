package fr.eriniumgroup.skyzer.exchange;

import fr.eriniumgroup.skyzer.chronicles.book.BookTabs;
import fr.eriniumgroup.skyzer.essentials.command.EriniumCommandMapping;
import fr.eriniumgroup.skyzer.exchange.directory.DirectoryCommands;
import fr.eriniumgroup.skyzer.exchange.directory.DirectoryWebActions;
import fr.eriniumgroup.skyzer.exchange.find.FindScreen;
import fr.eriniumgroup.skyzer.exchange.order.OrderCommands;
import fr.eriniumgroup.skyzer.exchange.order.OrderWebActions;
import fr.eriniumgroup.skyzer.exchange.stall.StallWebActions;
import fr.eriniumgroup.skyzer.exchange.trade.TradeCommands;
import fr.eriniumgroup.skyzer.exchange.trade.TradePicker;
import fr.eriniumgroup.skyzer.exchange.trade.TradeWebActions;
import fr.eriniumgroup.skyzer.web.WebScreens;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.DistExecutor;

/** Branchement des échanges entre joueurs (§9) : registres, écrans, actions, commandes, onglets du livre. */
public final class ExchangeSetup {

    private ExchangeSetup() {}

    /** Écrans web (aussi appelé par les tests). */
    public static void declareScreens() {
        WebScreens.declare("trade", "skyzer_beyond.exchange.trade.");
        WebScreens.declare("stall", "skyzer_beyond.exchange.stall.");
        WebScreens.declare("etals", "skyzer_beyond.exchange.etals.", "skyzer_beyond.book.tab.", "skyzer_beyond.dimension.");
        WebScreens.declare("orders", "skyzer_beyond.exchange.orders.", "skyzer_beyond.book.tab.");
    }

    public static void init(IEventBus modBus) {
        ExchangeContent.init();
        declareScreens();
        EriniumCommandMapping.addRoots("trade", "stalls", "orders");
        TradeWebActions.register();
        TradePicker.declare();
        FindScreen.declare();
        StallWebActions.register();
        DirectoryWebActions.register();
        OrderWebActions.register();
        BookTabs.register("orders", "orders", 30);
        BookTabs.register("etals", "etals", 50);
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> {
            TradeCommands.register(e.getDispatcher());
            DirectoryCommands.register(e.getDispatcher());
            OrderCommands.register(e.getDispatcher());
        });
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == fr.eriniumgroup.skyzer.core.registry.ModRegistries.MAIN_TAB.getKey()) {
                e.accept(ExchangeContent.STALL_ITEM.get());
            }
        });
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> fr.eriniumgroup.skyzer.client.exchange.ExchangeClient.init(modBus));
    }
}
