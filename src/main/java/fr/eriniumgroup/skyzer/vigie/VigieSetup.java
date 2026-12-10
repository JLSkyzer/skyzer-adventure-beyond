package fr.eriniumgroup.skyzer.vigie;

import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import fr.eriniumgroup.skyzer.web.WebScreens;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.RegisterGameTestsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;

/** Module Vigie : bloc, objet, écran et recette n'existent que si AE2 est chargé (la configuration, toujours). */
public final class VigieSetup {

    private VigieSetup() {}

    public static boolean available() {
        return ModList.get().isLoaded("ae2");
    }

    public static void init(IEventBus modBus) {
        if (!available()) {
            return;
        }
        VigieContent.init();
        fr.eriniumgroup.skyzer.compat.ae2.Ae2Vigie.init(modBus);
        WebScreens.declare("vigie", "skyzer_beyond.vigie.ui.");
        VigieHandlers.register();
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == ModRegistries.MAIN_TAB.getKey()) {
                e.accept(VigieContent.STOCK_WATCHER_ITEM.get());
            }
        });
        // pas de @GameTestHolder sur ces classes : sans AE2 elles ne doivent pas être chargées
        modBus.addListener((RegisterGameTestsEvent e) -> {
            e.register(fr.eriniumgroup.skyzer.gametest.VigieGameTests.class);
            e.register(fr.eriniumgroup.skyzer.gametest.VigiePerfGameTests.class);
        });
    }
}
