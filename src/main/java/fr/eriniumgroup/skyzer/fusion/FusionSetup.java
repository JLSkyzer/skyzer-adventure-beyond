package fr.eriniumgroup.skyzer.fusion;

import com.simibubi.create.api.stress.BlockStressValues;
import fr.eriniumgroup.skyzer.core.registry.ModRegistries;
import fr.eriniumgroup.skyzer.fusion.upgrade.UltimateUpgrades;
import fr.eriniumgroup.skyzer.web.WebScreens;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

/** Branchement de la Fusion (M15). */
public final class FusionSetup {

    private FusionSetup() {}

    public static void init(IEventBus modBus) {
        FusionContent.init();
        UltimateUpgrades.register();
        declareScreens();
        FusionWebActions.register();
        modBus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(() ->
                BlockStressValues.IMPACTS.register(FusionContent.KINETIC_PORT.get(), FusionConfig::stressImpact)));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == ModRegistries.MAIN_TAB.getKey()) {
                FusionContent.items().forEach(e::accept);
                UltimateUpgrades.items().forEach(e::accept);
            }
        });
    }

    /** Écran web de la Fusion (aussi appelé par les tests, sans bus d'événements). */
    public static void declareScreens() {
        WebScreens.declare("fusion", "skyzer_beyond.fusion.screen.", "skyzer_beyond.fusion.part.");
    }
}
