package fr.eriniumgroup.skyzer.vigie;

import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import fr.eriniumgroup.skyzer.web.WebScreens;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;

/** Module Vigie (S10) : un bloc qui lit le stock de l'Entrepôt et sort de la redstone. */
public final class VigieSetup {

    private VigieSetup() {}

    public static void init(IEventBus modBus) {
        VigieContent.init();
        WebScreens.declare("vigie", "skyzer_beyond.vigie.ui.");
        VigieHandlers.register();
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == ModRegistries.MAIN_TAB.getKey()) {
                e.accept(VigieContent.STOCK_WATCHER_ITEM.get());
            }
        });
    }
}
