package fr.eriniumgroup.skyzer.relic;

import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;

/** Branchement des reliques (M15). */
public final class RelicSetup {

    private RelicSetup() {}

    public static void init(IEventBus modBus) {
        RelicContent.init();
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == ModRegistries.MAIN_TAB.getKey()) {
                RelicContent.all().forEach(e::accept);
            }
        });
        MinecraftForge.EVENT_BUS.register(RelicEffects.class);
    }
}
